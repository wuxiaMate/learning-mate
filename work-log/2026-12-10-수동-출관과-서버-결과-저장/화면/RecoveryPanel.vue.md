# RecoveryPanel.vue

이전 화면에서 로컬 종료만 된 수련을 서버에서도 마칠 수 있어요. [원본 파일](../../../frontend/src/components/panels/RecoveryPanel.vue)

```vue
<!-- 추가 또는 수정 -->
import { endFocusSession } from '@/api/sessions'
import { formatDuration } from '@/lib/dates'
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
async function closePreviousSession() {
  if (!props.itemKey || closingPrevious.value) return
  closingPrevious.value = true
  closeError.value = ''
  previousEndedAt ??= new Date().toISOString()
  try {
    await endFocusSession(props.itemKey, previousEndedAt)
    if (!disposed) yard.closePanel()
  } catch (cause) {
    if (!disposed) closeError.value = errorMessage(cause, '출관을 확인하지 못했어요.')
  } finally {
    closingPrevious.value = false
  }
}

async function resume() {
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
        서버 수련 마치기
      </button>
    </div>
<!-- … 기존 구현 생략 -->
```
