import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { errorCode, errorMessage, NETWORK_ERROR } from '@/api/errors'
import { createSessionEventOutbox } from '@/api/sessionEvents'
import { endFocusSession } from '@/api/sessions'
import { createCameraJudge } from '@/lib/cameraAi'
import { SERVICE_TIME_ZONE, zonedDateKey } from '@/lib/dates'
import { eventLabel, PAUSE_REASONS, UNKNOWN_REASONS } from '@/lib/records'
import { trainingReward } from '@/lib/reward'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import {
  createTimelapseCapture,
  discardTimelapseFrames,
  finalizeTimelapse,
  timelapseEnabled,
} from '@/lib/timelapse'
import { useGrowthStore } from './growth'
import { useJournalStore } from './journal'

/**
 * 진행 중인 폐관 수련·운기 조식 (시안 training-yard.js)
 * - target이 있으면 폐관 수련(집중 시간 목표), null이면 운기 조식이에요.
 * - 5초마다, 그리고 상태가 바뀔 때마다 브라우저에 저장해 두고 새로고침하면 일시정지 상태로 복구해요.
 */
export const SESSION_STORAGE_KEY = 'learning-mate-pc-active-session'
const TICK_MS = 250
const CHECKPOINT_MS = 5000
const RECOVERY_GAP_MS = 120_000

/** 1. 카메라 AI 판정에서 시간을 멈출 이유 선택, 없으면 null. 다시 확인하는 중이면 이전 판정 불가 이유 유지 */
function holdReason({ presence, reason, usingPhone, attention }, current) {
  if (presence === 'NOT_VISIBLE') return 'AWAY'
  if (presence === 'UNKNOWN') {
    if (reason in UNKNOWN_REASONS) return reason
    return current in UNKNOWN_REASONS ? current : 'OTHER'
  }
  if (usingPhone) return 'PHONE_USE'
  return attention in PAUSE_REASONS ? attention : null
}

export const useTrainingStore = defineStore('training', () => {
  const session = ref(null)
  // 화면을 다시 그리기 위한 시계예요. 타이머가 돌 때마다 바뀌어요.
  const tick = ref(performance.now())
  // 수련 풍경(전체 화면)을 띄우고 있는지
  const sceneActive = ref(false)
  // 방금 마친 수련의 저장 결과 (수련 상세에서 '다시 저장', '계획 완료 처리'에 써요)
  const result = shallowRef(null)
  const storageKey = ref(SESSION_STORAGE_KEY)
  const eventSyncMessage = ref('')
  const ending = ref(false)
  const endError = ref('')
  const focusView = ref(false)
  const cameraLost = ref(false)
  const timelapseMessage = ref('')
  // 화면에서도 같은 스트림을 사용하도록 브라우저 객체를 그대로 보관해요.
  const cameraStream = shallowRef(null)
  let stopTimelapse
  // 카메라 AI: off(카메라 없음) → checking → on, 연결하지 못하면 failed
  const cameraAi = ref({ status: 'off', usingPhone: false, attention: 'UNKNOWN', notice: null })
  let stopCameraJudge
  let judgedHold = null
  let resumeAfterCamera = false
  const outbox = createSessionEventOutbox()
  let timer = null
  let lastCheckpoint = 0

  function elapsedOf(current, now = performance.now()) {
    if (!current) return 0
    const elapsed = current.accumulated + (current.started === null ? 0 : now - current.started)
    return elapsed
  }

  const elapsed = computed(() => elapsedOf(session.value, tick.value))
  /** 1. 자리 비움과 판정 불가로 집중률에서 빠진 시간(밀리초), 지금 빠지는 중이면 현재까지 포함 */
  function lostOf(current, now = performance.now()) {
    if (!current) return 0
    return (current.lost ?? 0) + (current.lostStarted == null ? 0 : now - current.lostStarted)
  }

  /**
   * 집중률에서 빠지는 구간 전환
   * 1. 진행 중이던 구간이 있으면 지금까지의 시간을 더하고 닫음
   * 2. since가 있으면 그 시점부터 새 구간 시작
   */
  function markLost(current, since = null) {
    current.lost = lostOf(current)
    current.lostStarted = since
  }

  // 지금 마치면 받을 내공. 목표 달성·집중률에 따라 배율도 함께 변경
  const expectedReward = computed(() => {
    const current = session.value
    if (!current) return null
    const now = tick.value
    const solarTerm = useGrowthStore().summary?.solarTerm ?? null
    return trainingReward(elapsedOf(current, now), current.target, lostOf(current, now), solarTerm)
  })
  const breathing = computed(() => session.value?.target === null)
  const paused = computed(() => session.value?.started === null)
  const achieved = computed(
    () => Boolean(session.value) && !breathing.value && elapsed.value >= session.value.target,
  )

  // AI가 시간을 멈춘 이유: AWAY(자리 이탈), LOW_LIGHT·OCCLUDED·OTHER(판정 불가), PHONE_USE, HEAD_DOWN, EYES_CLOSED, FACE_HIDDEN.
  // 직접 멈췄으면 null이에요.
  const hold = computed(() => session.value?.hold ?? null)

  /** 수련을 떠나거나 카메라를 바꿀 때 촬영과 AI 판정을 끝내고 스트림을 비워요. */
  function releaseCamera() {
    stopCameraJudge?.()
    stopCameraJudge = undefined
    setCameraAiStatus('off')
    stopTimelapse?.()
    stopTimelapse = undefined
    timelapseMessage.value = ''
    cameraStream.value?.getTracks().forEach((track) => track.stop())
    cameraStream.value = null
    cameraLost.value = false
  }

  function setCameraAiStatus(status) {
    cameraAi.value = { status, usingPhone: false, attention: 'UNKNOWN', notice: null }
  }

  /**
   * 카메라 AI 판정을 수련에 반영해요.
   * 1. 자리 이탈, 어둡거나 가려진 화면, 휴대폰 사용, 엎드림, 눈 감음, 얼굴 안 보임이면 시간을 멈추고, 그 상태가 끝나면 이어요.
   * 2. 자리 이탈은 확인에 걸린 시간을 빼고 자리를 뜬 시점에 멈춘 것으로 기록해요.
   * 3. 직접 멈춘 수련은 건드리지 않아요. AI가 멈춘 수련을 직접 이으면 판정이 바뀔 때까지 그대로 둬요.
   */
  function applyJudgment(judgment) {
    const current = session.value
    if (!current || current.pendingEndAt || cameraLost.value) return
    if (current.started === null && !current.hold) return
    const { usingPhone, attention, notice = null, awaySeconds } = judgment
    cameraAi.value = { status: 'on', usingPhone, attention, notice }
    const next = holdReason(judgment, judgedHold)
    if (next === judgedHold) return
    judgedHold = next
    if (next === null) {
      if (!current.hold) return
      current.hold = null
      current.started = performance.now()
      markLost(current)
      current.events.push({ label: '수련 재개', time: Date.now() })
      recordEvent(current, 'FOCUS', 'AI')
    } else {
      const now = Date.now()
      // 이벤트는 시간 순서대로만 저장되므로 마지막 이벤트보다 앞으로는 되돌리지 않아요.
      const since =
        next === 'AWAY'
          ? Math.min(
              now,
              Math.max(
                now - (awaySeconds ?? 0) * 1000,
                current.lastEventAt ?? current.startedAt + 1,
              ),
            )
          : now
      const running = current.started === null ? 0 : performance.now() - current.started
      current.accumulated = currentElapsed() - Math.min(now - since, running)
      current.started = null
      current.hold = next
      const type = next in PAUSE_REASONS ? 'PAUSE' : next in UNKNOWN_REASONS ? 'UNKNOWN' : next
      const reason = type === 'AWAY' ? null : next
      markLost(
        current,
        type === 'PAUSE' ? null : performance.now() - Math.min(now - since, running),
      )
      current.events.push({ label: eventLabel(type, reason), time: since })
      recordEvent(current, type, 'AI', reason, since)
    }
    tick.value = performance.now()
    save()
    void syncSessionEvents()
  }

  /** 준비 단계의 카메라를 수련, 타임랩스, AI 판정에서 함께 사용해요. */
  function attachCamera(stream) {
    releaseCamera()
    cameraStream.value = stream ?? null
    if (stream && session.value?.sessionId && timelapseEnabled()) {
      timelapseMessage.value = '타임랩스 촬영 준비됨'
      stopTimelapse = createTimelapseCapture(
        stream,
        () =>
          timelapseEnabled() &&
          !paused.value &&
          !cameraLost.value &&
          !document.hidden &&
          stream.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted)
            ? session.value?.sessionId
            : null,
        () => {
          timelapseMessage.value = '이 브라우저에서 타임랩스를 촬영하지 못했어요.'
        },
        (reason) => {
          if (reason === 'approval') {
            timelapseMessage.value =
              '이전 타임랩스를 수련 상세에서 보관하거나 버리면 촬영을 다시 시작해요.'
          } else if (reason === 'limit') {
            timelapseMessage.value = '기기 저장 한도에 도달해 타임랩스 촬영을 멈췄어요.'
          } else {
            timelapseMessage.value = '타임랩스 촬영 준비됨'
          }
        },
      )
    }
    if (stream && session.value) {
      judgedHold = hold.value
      setCameraAiStatus('checking')
      stopCameraJudge = createCameraJudge(
        stream,
        () =>
          Boolean(session.value) &&
          !session.value.pendingEndAt &&
          (!paused.value || hold.value !== null) &&
          !cameraLost.value &&
          !document.hidden &&
          stream.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted),
        setCameraAiStatus,
        applyJudgment,
      )
    }
    stream?.getVideoTracks().forEach((track) => {
      track.addEventListener(
        'ended',
        () => {
          const current = session.value
          if (cameraStream.value !== stream || !current || cameraLost.value) return
          resumeAfterCamera = current.started !== null
          cameraLost.value = true
          if (!resumeAfterCamera) return
          current.accumulated = currentElapsed()
          current.started = null
          markLost(current, performance.now())
          current.events.push({ label: '카메라 연결 끊김', time: Date.now() })
          recordEvent(current, 'UNKNOWN', 'SYSTEM', 'CAMERA_LOST')
          tick.value = performance.now()
          save()
          void syncSessionEvents()
        },
        { once: true },
      )
    })
  }

  async function reconnectCamera() {
    const current = session.value
    const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
    if (session.value !== current) {
      stream.getTracks().forEach((track) => track.stop())
      return
    }
    const resume = resumeAfterCamera
    resumeAfterCamera = false
    attachCamera(stream)
    if (resume && current.started === null) togglePause()
  }

  function currentElapsed() {
    return elapsedOf(session.value)
  }

  function save() {
    try {
      if (!session.value) {
        localStorage.removeItem(storageKey.value)
        return
      }
      const savedAt = Date.now()
      session.value.savedAt = savedAt
      localStorage.setItem(
        storageKey.value,
        JSON.stringify({
          ...session.value,
          started: null,
          hold: null,
          accumulated: currentElapsed(),
          lost: lostOf(session.value),
          lostStarted: null,
          savedAt,
        }),
      )
    } catch {
      // 저장소가 막혀 있어도 메모리에서 이어서 수련할 수 있어요.
    }
  }

  function eventKey(sessionId) {
    return storageKey.value + ':events:' + sessionId
  }

  function recordEvent(current, type, source = 'USER', reason = null, time = Date.now()) {
    current.lastEventAt = current.sessionId
      ? outbox.add(eventKey(current.sessionId), type, source, reason, time)
      : time
  }

  async function syncSessionEvents(options = {}) {
    const currentId = session.value?.sessionId
    const sessionId = options.sessionId ?? currentId ?? result.value?.sessionId
    if (!sessionId || (options.heartbeat && session.value?.pendingEndAt)) return
    const key = eventKey(sessionId)
    try {
      await outbox.flush(key, sessionId, {
        ...options,
        heartbeat: options.heartbeat && sessionId === currentId,
      })
      if (!options.keepalive && session.value?.sessionId === sessionId && !paused.value) {
        eventSyncMessage.value = ''
      }
    } catch (cause) {
      if (
        options.keepalive ||
        session.value?.sessionId !== sessionId ||
        key !== eventKey(sessionId)
      ) {
        return
      }
      const code = errorCode(cause)
      if (code === 'SESSION_ALREADY_ENDED') return code
      if (code === NETWORK_ERROR || cause.response?.status >= 500) {
        pauseServerSession('OFFLINE', false)
        eventSyncMessage.value = '연결이 끊겨 일시정지했어요.'
      } else {
        eventSyncMessage.value = errorMessage(cause, '수련 상태를 서버에 보내지 못했어요.')
      }
    }
  }

  function pauseServerSession(reason, send = true) {
    const current = session.value
    if (!current?.sessionId || (current.started === null && !current.hold)) return
    const now = Date.now()
    current.accumulated = currentElapsed()
    current.started = null
    current.hold = null
    markLost(current)
    current.events.push({
      label: reason === 'HIDDEN' ? '화면을 떠나 일시정지' : '연결이 끊겨 일시정지',
      time: now,
    })
    recordEvent(current, 'PAUSE', 'SYSTEM', reason)
    eventSyncMessage.value =
      reason === 'HIDDEN' ? '화면을 떠나 일시정지했어요.' : '연결이 끊겨 일시정지했어요.'
    tick.value = performance.now()
    save()
    if (send) void syncSessionEvents({ keepalive: reason === 'HIDDEN' })
  }

  function runTick() {
    const current = session.value
    if (!current) return
    tick.value = performance.now()
    const duration = currentElapsed()
    if (
      current.target !== null &&
      duration >= current.target &&
      !current.events.some(({ label }) => label === '목표 달성')
    ) {
      current.events.push({ label: '목표 달성', time: Date.now() })
      recordEvent(current, 'GOAL_REACHED')
      save()
    }
    if (Date.now() - lastCheckpoint >= CHECKPOINT_MS && current.started !== null) {
      save()
      lastCheckpoint = Date.now()
    }
  }

  function runTimer() {
    clearInterval(timer)
    lastCheckpoint = Date.now()
    timer = setInterval(runTick, TICK_MS)
  }

  function stopTimer() {
    clearInterval(timer)
    timer = null
  }

  function start({
    name,
    subject = '',
    subjectId,
    tag = '',
    exam = '',
    examName,
    planId = '',
    target = null,
    mode = 'manual',
    environment,
    sessionId,
    startedAt,
  }) {
    const now = startedAt ?? Date.now()
    eventSyncMessage.value = ''
    endError.value = ''
    focusView.value = false
    session.value = {
      ...(sessionId === undefined ? {} : { sessionId }),
      name,
      subject,
      ...(subjectId === undefined ? {} : { subjectId }),
      tag: tag ?? '',
      exam: exam ?? '',
      ...(examName === undefined ? {} : { examName }),
      planId: planId ?? '',
      target,
      mode,
      environment,
      startedAt: now,
      accumulated: 0,
      started: performance.now(),
      events: [{ label: '수련 시작', time: now }],
    }
    tick.value = performance.now()
    runTimer()
    sceneActive.value = true
    save()
  }

  function togglePause(resume = session.value?.started === null) {
    const current = session.value
    if (!current || current.pendingEndAt || cameraLost.value) return
    if (resume) {
      if (current.sessionId && navigator.onLine === false) {
        eventSyncMessage.value = '인터넷에 연결한 뒤 수련을 이어가 주세요.'
        return
      }
      current.started = performance.now()
      current.hold = null
      markLost(current)
      eventSyncMessage.value = ''
      current.gapExcluded = false
      current.events.push({ label: '수련 재개', time: Date.now() })
      recordEvent(current, 'FOCUS')
      if (timer === null) runTimer()
    } else {
      current.accumulated = currentElapsed()
      current.started = null
      current.hold = null
      markLost(current)
      current.events.push({ label: '수동 일시정지', time: Date.now() })
      recordEvent(current, 'PAUSE')
    }
    tick.value = performance.now()
    save()
    if (current.sessionId) void syncSessionEvents()
  }

  /** 수련을 멈추고 연무장으로 나가요. 수련은 일시정지 상태로 남아요. */
  function visitYard() {
    if (session.value && (session.value.started !== null || hold.value)) togglePause(false)
    sceneActive.value = false
    releaseCamera()
  }

  async function finishOnServer() {
    const current = session.value
    if (!current?.sessionId || ending.value) return null
    const key = eventKey(current.sessionId)
    ending.value = true
    endError.value = ''
    if (!current.pendingEndAt) {
      current.accumulated = currentElapsed()
      current.started = null
      markLost(current)
      current.pendingEndAt = new Date().toISOString()
      tick.value = performance.now()
      save()
    }
    try {
      try {
        await outbox.flush(key, current.sessionId)
      } catch (cause) {
        // 다른 곳에서 먼저 끝낸 수련이라면 출관 API에서 그 결과를 다시 읽어요.
        if (errorCode(cause) !== 'SESSION_ALREADY_ENDED') throw cause
      }
      let outcome
      try {
        outcome = await endFocusSession(current.sessionId, current.pendingEndAt)
      } catch (cause) {
        if (errorCode(cause) === 'INVALID_EVENT_TIME' && session.value === current) {
          delete current.pendingEndAt
          save()
        }
        throw cause
      }
      outbox.discard(key)
      if (session.value !== current || key !== eventKey(current.sessionId)) return null
      return finish(outcome)
    } catch (cause) {
      if (session.value === current) {
        endError.value = errorMessage(cause, '출관을 확인하지 못했어요. 다시 시도해 주세요.')
      }
      return null
    } finally {
      ending.value = false
    }
  }

  /** 수련을 마치고 수련록에 남겨요. 저장 결과는 result에 담겨요. */
  function finish(outcome) {
    const current = session.value
    if (!current) return null
    const journal = useJournalStore()
    const duration = outcome ? outcome.focusSeconds * 1000 : currentElapsed()
    if (current.sessionId) {
      try {
        localStorage.setItem(storageKey.value + ':finished', current.sessionId)
      } catch {
        // 저장소가 막히면 현재 화면의 출관 결과로만 식별해요.
      }
    }
    const { name, subject, subjectId, startedAt, tag, exam, target, mode, planId, events } = current
    const plan = journal.getPlan(planId)
    const savedExamName = (plan?.exam === exam ? plan?.examName : undefined) ?? current.examName
    stopTimer()
    releaseCamera()
    if (current.sessionId && globalThis.indexedDB) {
      const localVideo =
        outcome?.status === 'DISCARDED'
          ? discardTimelapseFrames(current.sessionId)
          : finalizeTimelapse(current.sessionId, zonedDateKey(startedAt, SERVICE_TIME_ZONE))
      // 영상 저장 실패와 한도 경고는 수련 상세에서 따로 처리해요.
      void localVideo.catch(() => {})
    }
    session.value = null
    // 끝난 수련의 일시정지 안내가 연무장에 남지 않게 해요.
    eventSyncMessage.value = ''
    const estimate = trainingReward(
      duration,
      target,
      lostOf(current),
      useGrowthStore().summary?.solarTerm ?? null,
    )
    const decision = outcome?.reward
    const reward = decision?.amount ?? estimate.reward
    const penalized = decision?.penalized ?? estimate.penalized
    const goalReached = decision?.goalReached ?? estimate.goalReached
    const solarTerm = decision ? (decision.event?.name ?? null) : estimate.solarTerm
    const measuredSeconds = outcome
      ? outcome.focusSeconds + outcome.awaySeconds + outcome.unknownSeconds
      : 0
    const focusRate = Number.isFinite(measuredSeconds)
      ? measuredSeconds
        ? Math.floor((outcome.focusSeconds * 100) / measuredSeconds)
        : 0
      : null
    const entry = {
      ...(outcome
        ? {
            sessionId: outcome.id,
            status: outcome.status,
            pushedPlanCount: outcome.pushedPlanCount ?? 0,
            endedAt: outcome.endedAt,
            endReason: outcome.endReason,
            focusRate,
          }
        : {}),
      ...(decision ? { rewardDecision: decision } : {}),
      name,
      subject,
      ...(subjectId === undefined ? {} : { subjectId }),
      startedAt,
      duration,
      tag,
      exam,
      ...(exam ? { examName: journal.examName(exam, savedExamName) } : {}),
      target,
      mode,
      planId,
      reward,
      penalized,
      goalReached,
      solarTerm,
      events: [
        ...events,
        {
          label: target === null ? '운기 조식 종료' : '출관',
          time: outcome ? Date.parse(outcome.endedAt) : Date.now(),
        },
      ],
    }
    const saved = journal.addRecord(entry)
    // 수련록에 들어간 기록(반응형)을 붙잡아 두면 상세 화면에서 고친 내용이 바로 보여요.
    const index = entry.sessionId
      ? journal.records.findIndex((record) => record.sessionId === entry.sessionId)
      : journal.records.indexOf(entry)
    result.value = {
      entry: index >= 0 ? journal.records[index] : entry,
      sessionId: current.sessionId,
      saved,
      completed: false,
    }
    save()
    sceneActive.value = false
    return result.value
  }

  function retrySave() {
    if (!result.value) return false
    const journal = useJournalStore()
    result.value = { ...result.value, saved: journal.addRecord(result.value.entry) }
    return result.value.saved
  }

  function markPlanCompleted() {
    if (!result.value) return
    useJournalStore().completePlan(result.value.entry.planId)
    result.value = { ...result.value, completed: true }
  }

  /** 새로고침이나 다시 로그인한 뒤 저장해 둔 수련을 일시정지 상태로 되살려요. */
  function restore(owner = '') {
    storageKey.value = owner ? SESSION_STORAGE_KEY + ':' + owner : SESSION_STORAGE_KEY
    eventSyncMessage.value = ''
    stopTimer()
    sceneActive.value = false
    let saved
    try {
      saved = JSON.parse(localStorage.getItem(storageKey.value))
    } catch {
      saved = null
    }
    session.value = saved
    if (!saved) return
    if (!saved.pendingEndAt && saved.events.at(-1)?.label !== '수동 일시정지') {
      saved.events.push({ label: '복구 대기 (일시정지)', time: saved.savedAt })
    }
    tick.value = performance.now()
    runTimer()
  }

  function wasFinishedLocally(sessionId) {
    if (result.value?.sessionId === sessionId) return true
    try {
      return localStorage.getItem(storageKey.value + ':finished') === sessionId
    } catch {
      return false
    }
  }

  function restoreActive(remote) {
    const lost = (remote.unfocusedSecondsSoFar ?? 0) * 1000
    const matching = session.value?.sessionId === remote.id ? session.value : null
    const lastSeen = Date.parse(remote.lastSeenAt) || matching?.savedAt || Date.now()
    const gapExcluded = Date.now() - lastSeen > RECOVERY_GAP_MS
    const serverElapsed = Number.isFinite(remote.focusSecondsSoFar)
      ? remote.focusSecondsSoFar * 1000
      : null
    if (!matching) {
      const startedAt = Date.parse(remote.startedAt)
      session.value = {
        sessionId: remote.id,
        name: remote.title,
        ...(remote.planId ? { planId: remote.planId } : {}),
        subjectId: remote.subjectId ?? null,
        exam: remote.examId ?? '',
        mode: 'camera-connected',
        target: remote.targetSeconds === null ? null : remote.targetSeconds * 1000,
        environment: { place: remote.placeCode.toLowerCase() },
        startedAt,
        savedAt: lastSeen,
        accumulated: serverElapsed ?? 0,
        started: null,
        events: [{ label: '수련 시작', time: startedAt }],
      }
    } else if (gapExcluded && serverElapsed !== null) {
      // 오래 끊긴 동안 저장된 로컬 시간이 서버에서 제외한 공백을 되살리지 않게 해요.
      matching.accumulated = serverElapsed
    }
    session.value.lost = lost
    session.value.lostStarted = null
    session.value.gapExcluded ||= gapExcluded
    sceneActive.value = false
    stopTimer()
  }

  function discardRecovery() {
    releaseCamera()
    stopTimer()
    sceneActive.value = false
    session.value = null
    eventSyncMessage.value = ''
    save()
  }

  /** 로그아웃할 때 진행 중인 수련을 멈춰 저장하고 화면 상태를 비워요. */
  function suspend() {
    releaseCamera()
    if (session.value && (session.value.started !== null || hold.value)) togglePause(false)
    save()
    stopTimer()
    sceneActive.value = false
    session.value = null
    result.value = null
    eventSyncMessage.value = ''
  }

  /**
   * 수련 화면의 과목 연결 갱신
   * 1. 진행 중 수련의 표시를 갱신하고 저장
   * 2. 아직 브라우저에 저장되지 않은 출관 결과에도 변경 반영
   */
  function syncSubjectLinks(lookup, findId) {
    if (reconcileSubjectLink(session.value, lookup, findId)) save()
    reconcileSubjectLink(result.value?.entry, lookup, findId)
  }

  return {
    session,
    focusView,
    cameraLost,
    cameraStream,
    cameraAi,
    hold,
    timelapseMessage,
    attachCamera,
    reconnectCamera,
    tick,
    sceneActive,
    result,
    elapsed,
    expectedReward,
    breathing,
    paused,
    achieved,
    currentElapsed,
    eventSyncMessage,
    syncSessionEvents,
    pauseServerSession,
    start,
    togglePause,
    visitYard,
    finish,
    retrySave,
    markPlanCompleted,
    ending,
    endError,
    finishOnServer,
    restore,
    restoreActive,
    wasFinishedLocally,
    discardRecovery,
    suspend,
    syncSubjectLinks,
    save,
  }
})
