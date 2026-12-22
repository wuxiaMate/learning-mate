<script setup>
import { computed, onMounted } from 'vue'
import { daysBetween } from '@/lib/dates'
import { examStage } from '@/lib/studyMaterial'
import { loadOrder } from '@/lib/studyOrder'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 학습 에이전트로 만든 내 계획 목록. 계획은 시험마다 하나씩이다. */
const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const yard = useYardStore()

const plans = computed(() => {
  const today = journal.focusToday()
  return exams.items
    .filter((exam) => exam.examDate >= today && examStage(exam.name))
    .map((exam) => ({
      exam,
      days: daysBetween(today, exam.examDate),
      order: loadOrder(auth.user?.id, exam.id),
    }))
    .filter(({ order }) => order)
    .sort((left, right) => left.days - right.days || left.exam.id.localeCompare(right.exam.id))
})

onMounted(() => {
  journal.syncFocusDay()
  void exams.refresh()
})
</script>

<template>
  <div class="agent-layout side-data">
    <p v-if="exams.loading && !exams.items.length" class="journal-empty" role="status">
      계획을 불러오는 중이에요.
    </p>
    <div v-else-if="exams.error">
      <p class="hint" role="alert">{{ exams.error }}</p>
      <button class="side-text-button" type="button" @click="exams.refresh()">다시 불러오기</button>
    </div>
    <template v-else>
      <p v-if="!plans.length" class="journal-empty">
        아직 만든 계획이 없어요. 시험을 고르면 이번 주에 볼 단원을 정해 드려요.
      </p>
      <button
        v-for="{ exam, days, order } in plans"
        :key="exam.id"
        class="study-plan"
        type="button"
        @click="yard.openPanel('material-exam', { exam })"
      >
        <span>
          <strong>{{ exam.name }}</strong>
          <b>{{ days ? `D-${days}` : 'D-Day' }}</b>
        </span>
        <small>{{ exam.examDate }} · {{ order.reason }}</small>
      </button>
      <button
        class="primary"
        type="button"
        data-open="study-plan-edit"
        @click="yard.openPanel('study-plan-edit')"
      >
        + 새 계획 만들기
      </button>
    </template>
  </div>
</template>

<style scoped>
.side-data .study-plan {
  display: grid;
  gap: 6px;
  width: 100%;
  padding: 12px 14px;
  border: 1px solid #c7a46b;
  border-radius: 6px;
  color: var(--paper);
  background: #fffaf0;
  text-align: left;
}
.side-data .study-plan:hover {
  background: #fff1e2;
}
.study-plan span {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.study-plan strong {
  min-width: 0;
  font-size: 18px;
  overflow-wrap: anywhere;
}
.study-plan b {
  flex: none;
  color: var(--cinnabar);
}
.study-plan small {
  color: var(--soft);
  font-size: 13px;
}
</style>
