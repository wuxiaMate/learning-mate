# 공통 대화상자와 초점 복원

[원본 frontend/src/components/yard/ScrollPanel.vue](../../../frontend/src/components/yard/ScrollPanel.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

준비 단계와 상위 패널을 구분해 돌아간다. 직전 창의 닫기 이벤트로 새 창이 닫히지 않게 한다.

## 핵심 코드

```vue
<!-- 수정 · 공통 대화상자와 초점 복원 -->
<script setup>
// 긴 화면과 짧은 선택창의 제목, 초점, 닫기를 한 곳에서 처리한다.
import { computed, nextTick, ref, watch } from 'vue'
import { sideReferences } from '@/lib/references'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { PANEL_TITLES, REFERENCE_ROUTES, isReferencePanel, useYardStore } from '@/stores/yard'
import PlanBoard from './PlanBoard.vue'
import TrainingChoice from '@/components/yard/TrainingChoice.vue'
import SchedulePanel from '@/components/panels/SchedulePanel.vue'
// ... 기존 구현 생략
const emit = defineEmits(['closed'])
const yard = useYardStore()
const training = useTrainingStore()
const rooms = useRoomsStore()

const dialog = ref(null)
const content = ref(null)
const closeButton = ref(null)
let returnFocus = null

const PANELS = {
  training: TrainingChoice,
  schedule: SchedulePanel,
// ... 기존 구현 생략
}

const name = computed(() => yard.panel.name)
const options = computed(() => yard.panel.options)
// ... 기존 구현 생략
let boardTrigger
async function focusContent() {
  await nextTick()
  if (!content.value) return
  content.value.scrollTop = 0
  if (
    name.value === 'schedule' &&
    boardTrigger?.isConnected &&
    boardTrigger.getClientRects().length
  ) {
    boardTrigger.focus()
    boardTrigger = null
    return
  }
  const target = content.value.querySelector('[data-autofocus]') || closeButton.value
  target?.focus({ preventScroll: true })
}

watch(
  () => [yard.panel.open, yard.panel.key],
  ([open]) => {
    const element = dialog.value
    if (!element) return
    if (open) {
      if (document.activeElement?.closest('.yard-plan-board')) boardTrigger = document.activeElement
      if (!element.open) {
        returnFocus = document.activeElement
        element.showModal()
      }
      focusContent()
    } else if (element.open) {
      element.close()
    }
  },
)

function goBack() {
  const step = content.value?.querySelector('[data-setup-back]:not([hidden])')
  if (step) step.click()
  else yard.backPanel()
}

function onClose() {
  if (dialog.value?.open) return
  yard.closePanel()
  // 수련을 마친 뒤 풍경만 남아 있으면 연무장으로 돌아가요.
  if (!training.session && training.sceneActive) training.sceneActive = false
  const target =
    returnFocus?.isConnected && returnFocus.getClientRects().length ? returnFocus : null
  boardTrigger = null
  returnFocus = null
  emit('closed', target)
}
// ... 기존 구현 생략
</script>

<template>
  <dialog
    id="yard-panel"
    ref="dialog"
    class="panel"
    aria-labelledby="panel-title"
    :data-panel="name || null"
    :class="{ 'side-reference-panel': isReferencePanel(name) }"
    @cancel.prevent="yard.backPanel()"
    @close="onClose"
    @click="onClick"
  >
    <header class="panel-heading">
      <button
        v-if="yard.canGoBack"
        class="panel-back"
        type="button"
        aria-label="뒤로 가기"
        @click="goBack"
      >
        ‹
      </button>
<!-- ... 기존 구현 생략 -->
    </header>
    <div ref="content" class="panel-content">
      <PlanBoard v-show="name === 'schedule'" />
      <component
        :is="component"
        v-if="yard.panel.open && component"
        :key="yard.panel.key"
        v-bind="panelProps"
      />
    </div>
  </dialog>
</template>
```
