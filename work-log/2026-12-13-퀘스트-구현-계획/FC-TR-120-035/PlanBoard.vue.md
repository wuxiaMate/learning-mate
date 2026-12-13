# PlanBoard.vue · FC-TR-120-035

[원본](../../../frontend/src/components/yard/PlanBoard.vue) · [작업 기록](../README.md)

절기 안내의 적용 범위를 명시한다. 절기 안내에서 퀘스트 제외와 정액 지급 검증에 사용한다.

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
import { useGrowthStore } from '@/stores/growth'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
// … 기존 구현 생략
async function turn(step) {
  if (!adjacent(step)) return
  yard.boardIndex += step
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
      <p v-else-if="loadingTodayFocus && !todayStatus" class="journal-empty" role="status">
        오늘 순공을 불러오는 중이에요.
      </p>
      <p v-if="solarTerm" class="solar-term-bonus" role="note">
<!-- 수정 · 절기 안내의 적용 범위를 명시한다 -->
        {{ solarTerm }} 수련 · 수련 내공 {{ SOLAR_TERM_BONUS }}배 (퀘스트 제외)
      </p>
      <div v-if="todayStatus" class="status-progress-line">
        <progress
          id="journal-focus-progress"
          :max="todayStatus.goal"
```
