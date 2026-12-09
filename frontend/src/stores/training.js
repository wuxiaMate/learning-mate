import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import { useJournalStore } from './journal'

/**
 * 진행 중인 폐관 수련·운기 조식 (시안 training-yard.js)
 * - target이 있으면 폐관 수련(집중 시간 목표), null이면 운기 조식이에요.
 * - 5초마다, 그리고 상태가 바뀔 때마다 브라우저에 저장해 두고 새로고침하면 일시정지 상태로 복구해요.
 */
export const SESSION_STORAGE_KEY = 'learning-mate-pc-active-session'
const TICK_MS = 250
const CHECKPOINT_MS = 5000

/** 폐관 수련은 목표의 70% 미만이면 내공 0.5배, 목표를 채우면 1.2배(보너스 +20%)를 받아요. */
export function trainingReward(duration, target) {
  const baseReward = Math.floor(duration / 60000)
  const penalized = target !== null && duration * 10 < target * 7
  const bonus = target !== null && duration >= target ? Math.round(baseReward * 0.2) : 0
  const reward = penalized ? Math.floor(baseReward / 2) : baseReward + bonus
  return { reward, bonus, penalized }
}

export function rewardNote(record) {
  if (record.penalized) return ' (패널티 0.5배)'
  return record.bonus ? ' (폐관 보너스 +' + record.bonus + ')' : ''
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
  let timer = null
  let lastCheckpoint = 0

  function elapsedOf(current, now = performance.now()) {
    if (!current) return 0
    const elapsed = current.accumulated + (current.started === null ? 0 : now - current.started)
    return current.target === null ? elapsed : Math.min(elapsed, current.target)
  }

  const elapsed = computed(() => elapsedOf(session.value, tick.value))
  const breathing = computed(() => session.value?.target === null)
  const paused = computed(() => session.value?.started === null)
  const achieved = computed(
    () => Boolean(session.value) && !breathing.value && elapsed.value >= session.value.target,
  )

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
        JSON.stringify({ ...session.value, started: null, accumulated: currentElapsed(), savedAt }),
      )
    } catch {
      // 저장소가 막혀 있어도 메모리에서 이어서 수련할 수 있어요.
    }
  }

  function runTick() {
    const current = session.value
    if (!current) return
    tick.value = performance.now()
    const duration = currentElapsed()
    if (current.target !== null && duration >= current.target && current.started !== null) {
      current.accumulated = duration
      current.started = null
      current.events.push({ label: '목표 달성', time: Date.now() })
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
  }) {
    const now = Date.now()
    session.value = {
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

  function togglePause() {
    const current = session.value
    if (!current) return
    if (current.target !== null && currentElapsed() >= current.target) return
    if (current.started === null) {
      current.started = performance.now()
      current.events.push({ label: '수련 재개', time: Date.now() })
    } else {
      current.accumulated = currentElapsed()
      current.started = null
      current.events.push({ label: '수동 일시정지', time: Date.now() })
    }
    tick.value = performance.now()
    save()
  }

  /** 수련을 멈추고 연무장으로 나가요. 수련은 일시정지 상태로 남아요. */
  function visitYard() {
    if (session.value && session.value.started !== null) togglePause()
    sceneActive.value = false
  }

  /** 수련을 마치고 수련록에 남겨요. 저장 결과는 result에 담겨요. */
  function finish() {
    const current = session.value
    if (!current) return null
    const journal = useJournalStore()
    const duration = currentElapsed()
    const { name, subject, subjectId, startedAt, tag, exam, target, mode, planId, events } = current
    const plan = journal.getPlan(planId)
    const savedExamName = (plan?.exam === exam ? plan?.examName : undefined) ?? current.examName
    stopTimer()
    session.value = null
    const { reward, bonus, penalized } = trainingReward(duration, target)
    const entry = {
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
      bonus,
      penalized,
      events: [...events, { label: target === null ? '운기 조식 종료' : '출관', time: Date.now() }],
    }
    const saved = journal.addRecord(entry)
    // 수련록에 들어간 기록(반응형)을 붙잡아 두면 상세 화면에서 고친 내용이 바로 보여요.
    const index = journal.records.indexOf(entry)
    result.value = { entry: index >= 0 ? journal.records[index] : entry, saved, completed: false }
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
    if (saved.events.at(-1)?.label !== '수동 일시정지') {
      saved.events.push({ label: '복구 대기 (일시정지)', time: saved.savedAt })
    }
    tick.value = performance.now()
    runTimer()
  }

  /** 로그아웃할 때 진행 중인 수련을 멈춰 저장하고 화면 상태를 비워요. */
  function suspend() {
    if (session.value && session.value.started !== null) togglePause()
    save()
    stopTimer()
    sceneActive.value = false
    session.value = null
    result.value = null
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
    tick,
    sceneActive,
    result,
    elapsed,
    breathing,
    paused,
    achieved,
    currentElapsed,
    start,
    togglePause,
    visitYard,
    finish,
    retrySave,
    markPlanCompleted,
    restore,
    suspend,
    syncSubjectLinks,
    save,
  }
})
