# 날짜와 주간표, 관련 기능 진입

[원본 frontend/src/components/panels/SchedulePanel.vue](../../../frontend/src/components/panels/SchedulePanel.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

과목과 시험, 학습 에이전트를 목록 위에 배치한다. 선택 날짜의 계획 추가와 주간표 이동을 제공한다.

## 핵심 코드

```vue
<!-- 수정 · 날짜와 주간표, 관련 기능 진입 -->
<script setup>
// ... 기존 구현 생략
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import ScheduleEditor from './ScheduleEditor.vue'
// ... 기존 구현 생략
const yard = useYardStore()

const weekTable = ref(null)
// ... 기존 구현 생략
function openEditor(plan, date, time) {
  status.value = ''
  skippedDates.value = []
  editor.value = { plan, date: plan?.date ?? date, time: time ?? '', id: Date.now() }
  if (!editorDialog.value?.open) editorDialog.value?.showModal()
}
// ... 기존 구현 생략
</script>

<template>
  <div class="planner-tools">
    <button class="quiet-button" type="button" @click="yard.openPanel('taxonomy')">
      과목 관리
    </button>
    <button
      class="quiet-button"
      type="button"
      @click="yard.openPanel('taxonomy', { tab: 'exams' })"
    >
      시험 일정
    </button>
    <button
      class="primary schedule-agent-button"
      type="button"
      data-open="study-agent"
      @click="yard.openPanel('study-agent')"
    >
      <span aria-hidden="true">✦</span> 학습 에이전트
    </button>
  </div>
  <section id="journal-schedule" class="side-data">
    <div class="journal-date-nav">
      <button type="button" data-journal-step="-1" aria-label="이전 주" @click="step(-1)">‹</button>
      <strong id="journal-date-label" aria-live="polite">{{ rangeLabel }}</strong>
      <button type="button" data-journal-step="1" aria-label="다음 주" @click="step(1)">›</button>
      <button type="button" data-journal-today @click="goToday">오늘</button>
    </div>
    <div class="schedule-shortcuts">
      <button type="button" class="quiet-button" @click="weekTable.focus()">주간표 보기</button>
      <button
        type="button"
        class="primary"
        :disabled="loading || Boolean(error)"
        @click="openEditor(null, selected)"
      >
        + 계획 추가
      </button>
    </div>
<!-- ... 기존 구현 생략 -->
  </section>
</template>
```
