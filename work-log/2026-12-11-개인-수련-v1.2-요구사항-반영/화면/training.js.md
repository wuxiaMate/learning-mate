# training.js

목표 도달 후 순공을 계속 재고, 브라우저 카메라 연결과 서버 보상·종료 결과를 관리한다. [원본 파일](../../../frontend/src/stores/training.js)

```javascript
// 추가 또는 수정
  const storageKey = ref(SESSION_STORAGE_KEY)
  const eventSyncMessage = ref('')
  const ending = ref(false)
  const endError = ref('')
  const focusView = ref(false)
  const cameraLost = ref(false)
  let cameraStream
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
  const breathing = computed(() => session.value?.target === null)

// ... 기존 구현 생략

// 추가 또는 수정
  const achieved = computed(
    () => Boolean(session.value) && !breathing.value && elapsed.value >= session.value.target,
  )

  function releaseCamera() {
    cameraStream?.getTracks().forEach((track) => track.stop())
    cameraStream = undefined
    cameraLost.value = false
  }

  function attachCamera(stream) {
    releaseCamera()
    cameraStream = stream
    stream?.getVideoTracks().forEach((track) => {
      track.addEventListener(
        'ended',
        () => {
          const current = session.value
          if (cameraStream !== stream || !current || cameraLost.value) return
          resumeAfterCamera = current.started !== null
          cameraLost.value = true
          if (!resumeAfterCamera) return
          current.accumulated = currentElapsed()
          current.started = null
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

// ... 기존 구현 생략

// 추가 또는 수정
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

// ... 기존 구현 생략

// 추가 또는 수정
      ) {
        return
      }
      const code = errorCode(cause)
      if (code === 'SESSION_ALREADY_ENDED') return code
      if (code === NETWORK_ERROR || cause.response?.status >= 500) {
        pauseServerSession('OFFLINE', false)
        eventSyncMessage.value = '연결이 끊겨 일시정지했어요.'
      } else {

// ... 기존 구현 생략

// 추가 또는 수정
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

// ... 기존 구현 생략

// 추가 또는 수정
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

// ... 기존 구현 생략

// 추가 또는 수정
  }) {
    const now = startedAt ?? Date.now()
    eventSyncMessage.value = ''
    endError.value = ''
    focusView.value = false
    session.value = {
      ...(sessionId === undefined ? {} : { sessionId }),
      name,
      subject,

// ... 기존 구현 생략

// 추가 또는 수정
  }

  function togglePause() {
    const current = session.value
    if (!current || current.pendingEndAt || cameraLost.value) return
    if (current.started === null) {
      if (current.sessionId && navigator.onLine === false) {
        eventSyncMessage.value = '인터넷에 연결한 뒤 수련을 이어가 주세요.'
        return
      }
      current.started = performance.now()
      eventSyncMessage.value = ''
      current.gapExcluded = false
      current.events.push({ label: '수련 재개', time: Date.now() })
      recordEvent(current, 'FOCUS')
      if (timer === null) runTimer()

// ... 기존 구현 생략

// 추가 또는 수정
  /** 수련을 멈추고 연무장으로 나가요. 수련은 일시정지 상태로 남아요. */
  function visitYard() {
    if (session.value && session.value.started !== null) togglePause()
    sceneActive.value = false
    releaseCamera()
  }

  async function finishOnServer() {
    const current = session.value

// ... 기존 구현 생략

// 추가 또는 수정
    const { name, subject, subjectId, startedAt, tag, exam, target, mode, planId, events } = current
    const plan = journal.getPlan(planId)
    const savedExamName = (plan?.exam === exam ? plan?.examName : undefined) ?? current.examName
    stopTimer()
    releaseCamera()
    session.value = null
    const estimate = trainingReward(duration, target)
    const decision = outcome?.reward
    const reward = decision?.amount ?? estimate.reward
    const penalized = decision?.penalized ?? estimate.penalized
    const bonus = decision
      ? decision.goalReached && !penalized
        ? reward - decision.baseMinutes
        : 0
      : estimate.bonus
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

// ... 기존 구현 생략

// 추가 또는 수정
      session.value = {
        sessionId: remote.id,
        name: remote.title,
        ...(remote.planId ? { planId: remote.planId } : {}),
        mode: 'camera-connected',
        target: remote.targetSeconds === null ? null : remote.targetSeconds * 1000,
        environment: { place: remote.placeCode.toLowerCase() },
        startedAt,
        savedAt: lastSeen,

// ... 기존 구현 생략

// 추가 또는 수정
    stopTimer()
  }

  function discardRecovery() {
    releaseCamera()
    stopTimer()
    sceneActive.value = false
    session.value = null
    save()
  }

  /** 로그아웃할 때 진행 중인 수련을 멈춰 저장하고 화면 상태를 비워요. */
  function suspend() {
    releaseCamera()
    if (session.value && session.value.started !== null) togglePause()
    save()
    stopTimer()
    sceneActive.value = false

// ... 기존 구현 생략

// 추가 또는 수정
  }

  return {
    session,
    focusView,
    cameraLost,
    attachCamera,
    reconnectCamera,
    tick,
    sceneActive,
    result,
    elapsed,
```
