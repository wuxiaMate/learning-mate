# EndPanel.vue

전송 중 중복 클릭을 막고 실패 메시지를 보여줘요. [원본 파일](../../../frontend/src/components/panels/EndPanel.vue)

```vue
<!-- 추가 또는 수정 -->
<script setup>
// 출관 확인 (운기 조식은 마치기 확인). 연 순간까지의 순공을 보여 줘요.
import { formatElapsed } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const training = useTrainingStore()
const yard = useYardStore()
const breathing = training.breathing
const summary = formatElapsed(training.currentElapsed())
</script>

<template>
  <p class="tally">
    <span>지금까지 순공</span><strong id="end-summary">{{ summary }}</strong>
  </p>
  <p v-if="training.endError" class="hint" role="alert">{{ training.endError }}</p>
  <div class="choices dialog-actions">
    <button
      class="quiet-button"
      type="button"
      data-action="close"
      :disabled="training.ending || Boolean(training.session?.pendingEndAt)"
      @click="yard.closePanel()"
    >
      {{ breathing ? '계속 재기' : '계속 수련' }}
    </button>
    <button
      class="primary"
      type="button"
      data-action="finish"
      :disabled="training.ending"
      @click="yard.finishSession()"
    >
      {{ breathing ? '마치기' : '출관' }}
    </button>
  </div>
</template>
```
