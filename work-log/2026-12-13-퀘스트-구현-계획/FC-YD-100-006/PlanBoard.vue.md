# PlanBoard.vue · FC-YD-100-006

[원본](../../../frontend/src/components/yard/PlanBoard.vue) · [작업 기록](../README.md)

오늘 내공을 표시하고 날짜가 바뀌면 조회한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
// … 기존 구현 생략
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { getTodayFocus } from '@/api/statistics'
import { useApiQuery } from '@/composables/useApiQuery'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { dayFormatter, daysBetween, formatDuration, localDate, MINUTE } from '@/lib/dates'
import { planFocusLabel, scheduleDate } from '@/lib/plans'
import { SOLAR_TERM_BONUS, solarTermOn } from '@/lib/solarTerms'
import { useExamStore } from '@/stores/exams'
// 수정 · 오늘 내공을 표시하고 날짜가 바뀌면 조회한다
import { useGrowthStore } from '@/stores/growth'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

const growth = useGrowthStore()
const exams = useExamStore()
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

// … 기존 구현 생략
const clockLabel = computed(() => {
  const parts = Object.fromEntries(
    clockFormatter.formatToParts(clock.value).map(({ type, value }) => [type, value]),
  )
  return `${parts.month}.${parts.day} (${parts.weekday}) ${parts.hour}:${parts.minute}`
})
watch(
  () => journal.focusToday(),
  () => growth.refresh(),
)
const solarTerm = computed(() => solarTermOn(journal.focusToday()))

const previous = ref(null)
const next = ref(null)

// … 기존 구현 생략
async function turn(step) {
  if (!adjacent(step)) return
  yard.boardIndex += step
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
        <label v-if="todayStatus" class="status-today-title" for="journal-focus-progress">
          오늘 순공
        </label>
        <span v-else class="status-today-title">오늘 순공</span>
        <span v-if="growth.summary" class="today-power">
          오늘 내공 {{ growth.summary.todayPower.toLocaleString() }}
        </span>
        <time class="status-clock" :datetime="new Date(clock).toISOString()">
          {{ clockLabel }}<b v-if="solarTerm" class="solar-term-name"> ({{ solarTerm }})</b>
        </time>
      </div>
      <div v-if="todayStatus" class="status-today-values">
```
