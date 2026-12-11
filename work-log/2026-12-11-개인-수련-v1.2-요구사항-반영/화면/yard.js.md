# yard.js

자동 종료 결과를 서버 값으로 수련록에 반영하고 다른 기기 종료 대상 식별자를 전달한다. [원본 파일](../../../frontend/src/stores/yard.js)

```javascript
// 추가 또는 수정
  recovery: '진행 중인 수련 복구',
  'recovery-other-device': '진행 중인 수련',
  'recovery-awaiting-end': '서버에 남아 있는 수련',
  'recovery-auto-ended': '자동 종료된 수련 결과',
  'recovery-other-ended': '다른 기기 수련 결과',
  prepare: '폐관 수련',
  breathing: '운기 조식',
  records: '수련록',
  'record-search': '기록 찾기',

// ... 기존 구현 생략

// 추가 또는 수정
  })
  const recordView = ref(null)
  const trainingLookup = ref(false)
  const recoveryError = ref('')
  const setupNotice = ref('')
  const autoEndedSession = ref(null)
  let lookupGeneration = 0

  function setCurrent(route, origin) {

// ... 기존 구현 생략

// 추가 또는 수정
  async function checkTraining(requested, options = {}, resume) {
    // ... 기존 구현 생략
    try {
      // ... 기존 구현 생략
      if (remote) {
        // ... 기존 구현 생략
        training.restoreActive(remote)
        if (resume?.id === remote.id) {
          const camera = resume.takeCamera()
          return camera ? resumeSession(camera) : false
        }
        // ... 기존 구현 생략
      }

      // ... 기존 구현 생략
        try {
          const outcome = await getAutoEndedFocusSession(staleId)
          if (!isCurrent()) return false
          autoEndedSession.value = outcome
          training.finish({ ...outcome, status: outcome.status ?? 'ENDED' })
          showPanel('recovery-auto-ended')
          return true
        } catch (cause) {
          if (!isCurrent()) return false

// ... 기존 구현 생략

// 추가 또는 수정
    } catch (cause) {
      if (!isCurrent()) return false
      if (errorCode(cause) === 'SESSION_ON_OTHER_DEVICE') {
        if (training.session?.sessionId) training.discardRecovery()
        showPanel('recovery-other-device', { key: cause.response?.data?.error?.details?.sessionId })
        return true
      }
      recoveryError.value = errorMessage(
        cause,

// ... 기존 구현 생략

// 추가 또는 수정
    panel.open = false
  }

  /** 준비를 마치면 수련 풍경을 띄우고 두루마리와 탐색을 접어요. */
  function startSession(options, camera) {
    const training = useTrainingStore()
    training.start(options)
    training.attachCamera(camera)
    navOpen.value = false
    closePanel()
  }

// ... 기존 구현 생략

// 추가 또는 수정
  function resumeSession(camera) {
    const training = useTrainingStore()
    const current = training.session
    if (!current) return false
    if (camera) training.attachCamera(camera)
    closePanel()
    navOpen.value = false
    training.sceneActive = true
    if (current.started === null) training.togglePause()

// ... 기존 구현 생략

// 추가 또는 수정
    checkTraining,
    cancelTrainingLookup,
    trainingLookup,
    recoveryError,
    setupNotice,
    autoEndedSession,
    closePanel,
    startSession,
    finishSession,
```
