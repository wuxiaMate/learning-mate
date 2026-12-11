# PreparePanel.vue

개발 서버의 준비 화면에서 사용자가 선택한 때만 카메라 확인을 건너뛴다. 과목 검증과 입관 API는 유지한다. [원본 파일](../../../frontend/src/components/panels/PreparePanel.vue)

```javascript
import { computed, ref } from 'vue'

// 추가
const devCameraBypass = import.meta.env.DEV
const cameraSkipped = ref(false)

// ... 기존 구현 생략

const cameraReady = computed(() => connected.value || cameraSkipped.value)

function skipCameraForTest() {
  if (!devCameraBypass) return
  stopPreview()
  cameraSkipped.value = true
}

// 수정
async function submit() {
  if (starting.value) return
  if (step.value > 0 && !cameraSkipped.value && !hasLiveCamera()) {
    cameraTick.value += 1
    return
  }
  if (step.value < STEPS.length - 1) {
    if (step.value === 0) await serverSetupReady
    if (active) await showStep(step.value + 1)
    return
  }
  // ... 기존 구현 생략
}
```
