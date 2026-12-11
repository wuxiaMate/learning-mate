# RecoveryPanel.vue

개발 서버에서 카메라 요청을 건너뛰고 기존 서버 기반 수련 복구를 호출한다. [원본 파일](../../../frontend/src/components/panels/RecoveryPanel.vue)

```javascript
import { computed, onBeforeUnmount, ref } from 'vue'

// 추가
const devCameraBypass = import.meta.env.DEV

// 수정
async function resume(skipCamera = false) {
  if (!session.value || checkingCamera.value) return
  const expected = session.value
  checkingCamera.value = true
  cameraError.value = ''
  try {
    if (skipCamera && !devCameraBypass) return
    if (!skipCamera) {
      stream = await navigator.mediaDevices?.getUserMedia({ video: true, audio: false })
    }
    if (disposed || session.value !== expected) return
    const takeCamera = () => {
      if (disposed) return
      if (stream?.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted)) {
        const camera = stream
        stream = undefined
        return camera
      }
      cameraError.value = '카메라를 확인한 뒤 다시 시도해 주세요.'
    }
    if (expected.sessionId) {
      await yard.checkTraining(undefined, {}, { id: expected.sessionId, takeCamera, skipCamera })
    } else {
      const camera = skipCamera ? undefined : takeCamera()
      if (camera || skipCamera) yard.resumeSession(camera, skipCamera)
    }
  } catch {
    if (!disposed) cameraError.value = '카메라 권한과 연결을 확인한 뒤 다시 시도해 주세요.'
  } finally {
    stream?.getTracks().forEach((track) => track.stop())
    stream = undefined
    if (!disposed) checkingCamera.value = false
  }
}
```
