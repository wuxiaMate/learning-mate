# 학습 시간표 선택

[원본 frontend/src/components/panels/StudyAgentPanel.vue](../../../frontend/src/components/panels/StudyAgentPanel.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

손가락은 스크롤과 탭을 구분한다. 마우스는 끌어서 여러 칸을 고르고 키보드는 기본 버튼 동작을 사용한다.

## 핵심 코드

```vue
<!-- 수정 · 학습 시간표 선택 -->
<script setup>
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { WEEKDAYS, dayFormatter, localDate, shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  AGENT_FIELDS,
  AGENT_HOURS,
  AGENT_JOBS,
  AGENT_TARGETS,
  agentMaterials,
  buildCurriculum,
  slotKey,
} from '@/lib/studyAgent'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

// ... 기존 구현 생략
const slots = ref(new Set())
let painting = null
let touchInput = false

// ... 기존 구현 생략
function setSlot(key, on) {
  const next = new Set(slots.value)
  if (on) next.add(key)
  else next.delete(key)
  slots.value = next
}
// ... 기존 구현 생략
function startPaint(key, event) {
  touchInput = event.pointerType === 'touch'
  if (event.button !== 0 || touchInput) return
  event.preventDefault()
  painting = !slots.value.has(key)
  setSlot(key, painting)
  window.addEventListener('pointerup', stopPaint)
  window.addEventListener('pointercancel', stopPaint)
}

function paint(key) {
  if (painting !== null) setSlot(key, painting)
}

function stopPaint() {
  window.removeEventListener('pointerup', stopPaint)
  window.removeEventListener('pointercancel', stopPaint)
  painting = null
}

// 마우스 드래그는 pointerdown에서 처리하고 터치와 키보드는 click에서 처리한다.
function toggleOnClick(key, event) {
  if (event.detail && !touchInput) return
  setSlot(key, !slots.value.has(key))
}

onBeforeUnmount(stopPaint)
// ... 기존 구현 생략
</script>
```
