# 일정 현황과 수련 시작

[원본 frontend/src/components/yard/PlanBoard.vue](../../../frontend/src/components/yard/PlanBoard.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

일정 첫 화면에 오늘 현황과 계획, 시험을 제공하고 준비를 취소하면 눌렀던 계획으로 복귀한다.

## 핵심 코드

```vue
<!-- 수정 · 일정 현황과 수련 시작 -->
<script setup>
// ... 기존 구현 생략
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { getTodayFocus } from '@/api/statistics'
import { useApiQuery } from '@/composables/useApiQuery'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { dayFormatter, daysBetween, formatDuration, localDate, MINUTE } from '@/lib/dates'
import { planFocusLabel, scheduleDate } from '@/lib/plans'
import { SOLAR_TERM_BONUS, solarTermOn } from '@/lib/solarTerms'
import { useExamStore } from '@/stores/exams'
import { useGrowthStore } from '@/stores/growth'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

const growth = useGrowthStore()
const exams = useExamStore()
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()
// ... 기존 구현 생략
function preparePlan(plan, trigger) {
  trigger.focus({ preventScroll: true })
  yard.openPanel('prepare', { plan })
}
// ... 기존 구현 생략
</script>

<template>
<!-- ... 기존 구현 생략 -->
    <div id="yard-board-today" class="yard-plan-list" :hidden="yard.boardIndex !== 1">
      <ul v-if="today.length" class="plan-task-list" :style="{ '--plan-rows': today.length }">
        <li v-for="plan in today" :key="plan.id">
          <button class="plan-task" type="button" @click="preparePlan(plan, $event.currentTarget)">
            <time :datetime="plan.startsAt">{{ plan.date < planDay ? '00:00' : plan.time }}</time>
            <strong :title="plan.name">{{ plan.name }}</strong>
            <span>{{ planFocusLabel(plan, journal.planFocusDuration(plan.id)) }}</span>
          </button>
        </li>
      </ul>
      <p v-else-if="loading" class="board-empty" role="status">계획을 불러오는 중이에요.</p>
      <template v-else-if="error">
        <p class="board-empty" role="alert">{{ error }}</p>
        <button class="quiet-button" type="button" @click="refresh">다시 불러오기</button>
      </template>
      <p v-else class="board-empty">오늘 남은 일정이 없어요.</p>
    </div>
<!-- ... 기존 구현 생략 -->
</template>
```
