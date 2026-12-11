# yard.js

같은 세션을 본인 기기에서 찾은 뒤 개발용 이어하기를 처리하고 기록에 카메라 연결로 표시되지 않게 한다. [원본 파일](../../../frontend/src/stores/yard.js)

```javascript
// 수정
async function checkTraining(requested, options = {}, resume) {
  // ... 기존 구현 생략
        if (resume?.id === remote.id) {
          if (import.meta.env.DEV && resume.skipCamera) return resumeSession(undefined, true)
          const camera = resume.takeCamera()
          return camera ? resumeSession(camera) : false
        }
  // ... 기존 구현 생략
}

  function resumeSession(camera, skipCamera = false) {
    const training = useTrainingStore()
    const current = training.session
    if (!current) return false
    if (camera) {
      training.attachCamera(camera)
      current.mode = 'camera-connected'
    } else if (import.meta.env.DEV && skipCamera) {
      current.mode = 'dev-no-camera'
    }
    closePanel()
    navOpen.value = false
    training.sceneActive = true
    if (current.started === null) training.togglePause()
    return true
  }
```
