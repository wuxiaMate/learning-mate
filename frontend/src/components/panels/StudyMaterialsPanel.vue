<script setup>
import { computed, onMounted } from 'vue'
import { daysBetween } from '@/lib/dates'
import { examStage } from '@/lib/studyMaterial'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 학습 에이전트에서 추가한 시험의 자료 목록. 지난 시험도 남겨 두어 그때의 자료를 다시 받을 수 있다. */
const exams = useExamStore()
const journal = useJournalStore()
const yard = useYardStore()

const groups = computed(() => {
  const today = journal.focusToday()
  const rows = exams.studyItems
    .map((exam) => ({ exam, stage: examStage(exam.name), days: daysBetween(today, exam.examDate) }))
    .sort((left, right) => left.days - right.days || left.exam.id.localeCompare(right.exam.id))
  return [
    { title: '준비 중인 시험', upcoming: true, items: rows.filter(({ days }) => days >= 0) },
    { title: '지난 시험', items: rows.filter(({ days }) => days < 0).reverse() },
  ]
})

onMounted(() => {
  journal.syncFocusDay()
  void exams.refresh()
})
</script>

<template>
  <div class="side-data">
    <p v-if="exams.loading && !exams.studyItems.length" class="journal-empty" role="status">
      시험을 불러오는 중이에요.
    </p>
    <div v-else-if="exams.error">
      <p class="hint" role="alert">{{ exams.error }}</p>
      <button class="side-text-button" type="button" @click="exams.refresh()">다시 불러오기</button>
    </div>
    <template v-else>
      <section v-for="group in groups" :key="group.title" class="material-exams">
        <h3>{{ group.title }}</h3>
        <p v-if="!group.items.length" class="journal-empty">
          {{ group.title }}이 없어요.{{
            group.upcoming ? ' 학습 에이전트에서 시험을 추가해 주세요.' : ''
          }}
        </p>
        <button
          v-for="{ exam, stage, days } in group.items"
          :key="exam.id"
          class="material-exam"
          type="button"
          :disabled="!stage"
          @click="yard.openPanel('material-files', { exam })"
        >
          <span class="material-exam-name">
            <strong>{{ exam.name }}</strong>
            <span v-if="days >= 0" class="material-dday">{{ days ? `D-${days}` : 'D-Day' }}</span>
            <time v-else :datetime="exam.examDate">{{ exam.examDate }}</time>
          </span>
          <small v-if="!stage">아직 준비한 학습 자료가 없어요</small>
        </button>
      </section>
    </template>
  </div>
</template>

<style scoped>
.material-exams {
  display: grid;
  gap: 8px;
}
.material-exams + .material-exams {
  margin-top: 18px;
}
.material-exams h3,
.material-exams p {
  margin: 0;
}
.side-data .material-exam {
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
.side-data .material-exam:hover:enabled {
  background: #fff1e2;
}
.side-data .material-exam:disabled {
  border-color: var(--line);
  background: none;
  opacity: 1;
  cursor: default;
}
.material-exam-name {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.material-exam-name strong {
  min-width: 0;
  font-size: 18px;
  overflow-wrap: anywhere;
}
.material-exam-name > :last-child {
  flex: none;
}
.material-dday {
  color: var(--cinnabar);
  font-weight: 700;
}
small {
  color: var(--soft);
  font-size: 13px;
}
</style>
