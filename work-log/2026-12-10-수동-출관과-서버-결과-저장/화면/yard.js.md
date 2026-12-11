# yard.js

새로고침 후 대기 중인 출관을 열고, 출관이 확인되면 상세 화면을 열어요. [원본 파일](../../../frontend/src/stores/yard.js)

```javascript
// 추가 또는 수정
    if (training.session?.pendingEndAt) {
      showPanel('end')
      return true
    }
    const generation = ++lookupGeneration
    const { key, open } = panel
// … 기존 구현 생략

// 추가 또는 수정
  function closePanel() {
    if (panel.name === 'end' && useTrainingStore().ending) return
    panel.open = false
  }

  /** 준비를 마치면 수련 풍경을 띄우고 두루마리와 탐색을 접어요. */
  function startSession(options) {
    useTrainingStore().start(options)
    navOpen.value = false
    closePanel()
  }

  /** 출관(마치기)하고 실제 순공·보상·이벤트를 담은 수련 상세를 바로 열어요. */
  function finishSession() {
    const training = useTrainingStore()
    if (!training.session) return
    if (!training.session.sessionId) {
      training.finish()
      openPanel('record-detail', { origin: 'session-finish' })
      return
    }
    if (training.ending) return
    if (panel.name !== 'end' || !panel.open) showPanel('end')
    return training.finishOnServer().then((result) => {
      if (result) openPanel('record-detail', { origin: 'session-finish' })
    })
  }

  /**
// … 기존 구현 생략
```
