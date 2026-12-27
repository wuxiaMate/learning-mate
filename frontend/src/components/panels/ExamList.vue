<script setup>
import { computed, onMounted, ref } from 'vue'
import QualificationSearchDialog from '@/components/panels/QualificationSearchDialog.vue'
import { daysBetween } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const exams = useExamStore()
const journal = useJournalStore()
const subjects = useSubjectStore()
const yard = useYardStore()
const searching = ref(false)
const notice = ref('')

function onAdded(exam) {
  searching.value = false
  notice.value = `${exam.name} 시험을 추가했어요.`
}

const groups = computed(() => {
  const today = journal.focusToday()
  const upcoming = []
  const past = []
  const ordered = [...exams.items].sort(
    (left, right) => left.examDate.localeCompare(right.examDate) || left.id.localeCompare(right.id),
  )
  for (const exam of ordered) {
    if (exam.examDate >= today) upcoming.push(exam)
    else past.push(exam)
  }
  return [
    { title: '다가오는 시험', items: upcoming, past: false },
    { title: '지난 시험', items: past.reverse(), past: true },
  ]
})
const subjectNames = computed(() => new Map(subjects.items.map(({ id, name }) => [id, name])))

function countdown(examDate) {
  const days = daysBetween(journal.focusToday(), examDate)
  return days === 0 ? 'D-Day' : `D-${days}`
}

function linkedNames(exam) {
  return exam.subjectIds
    .map((id) => subjectNames.value.get(id))
    .filter(Boolean)
    .join(' · ')
}

onMounted(() => {
  journal.syncFocusDay()
  void exams.refresh()
})
</script>

<template>
  <section class="side-data side-list-section">
    <div class="side-section-heading">
      <button class="side-text-button" type="button" @click="yard.openPanel('exam-edit')">
        + 시험 추가
      </button>
      <button
        class="side-text-button"
        type="button"
        data-open="qualification-search"
        @click="searching = true"
      >
        ⌕ 시험 정보 찾기
      </button>
    </div>
    <p v-if="notice" class="hint" role="status">{{ notice }}</p>
    <QualificationSearchDialog v-if="searching" @close="searching = false" @added="onAdded" />
    <p v-if="exams.loading && !exams.items.length" class="journal-empty" role="status">
      시험을 불러오는 중이에요.
    </p>
    <div v-else-if="exams.error">
      <p class="hint" role="alert">{{ exams.error }}</p>
      <button class="side-text-button" type="button" @click="exams.refresh()">다시 불러오기</button>
    </div>
    <template v-else>
      <component
        :is="group.past ? 'details' : 'section'"
        v-for="group in groups"
        :key="group.title"
        class="exam-group"
      >
        <component :is="group.past ? 'summary' : 'h3'" class="exam-group-title">
          {{ group.title }}
        </component>
        <p v-if="!group.items.length" class="journal-empty">{{ group.title }}이 없어요.</p>
        <ul v-else class="side-list">
          <li v-for="exam in group.items" :key="exam.id" class="side-list-row">
            <div class="exam-list-item">
              <strong>{{ exam.name }}</strong>
              <small>
                <time :datetime="exam.examDate">{{ exam.examDate }}</time>
                <span v-if="!group.past" class="exam-countdown">{{
                  countdown(exam.examDate)
                }}</span>
              </small>
              <small>{{ linkedNames(exam) }}</small>
            </div>
            <button
              class="side-text-button"
              type="button"
              @click="yard.openPanel('exam-edit', { exam })"
            >
              수정
            </button>
          </li>
        </ul>
      </component>
    </template>
  </section>
</template>

<style scoped>
section.exam-group .side-list-row:last-child {
  border-bottom: 0;
}

.exam-group + .exam-group {
  border-top: 1px solid var(--line);
  margin-top: 12px;
  padding-top: 12px;
}

.exam-group-title {
  margin: 0 0 6px;
  font-size: 1rem;
  font-weight: 700;
}

summary {
  cursor: pointer;
}

.exam-list-item {
  min-width: 0;
  overflow-wrap: anywhere;
}

.exam-countdown {
  margin-inline-start: 8px;
  color: var(--cinnabar);
  font-weight: 700;
}
</style>
