<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getStudyMaterials } from '@/api/studyAgent'
import { daysBetween } from '@/lib/dates'
import { examStage, unitState } from '@/lib/studyMaterial'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 자료실의 시험 목록. 지난 시험도 남겨 두어 그때의 학습 자료를 다시 열 수 있다. */
const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const yard = useYardStore()
const progress = ref({})
const controller = new AbortController()

const groups = computed(() => {
  const today = journal.focusToday()
  const rows = exams.items
    .map((exam) => ({ exam, stage: examStage(exam.name), days: daysBetween(today, exam.examDate) }))
    .sort((left, right) => left.days - right.days || left.exam.id.localeCompare(right.exam.id))
  return [
    { title: '준비 중인 시험', upcoming: true, items: rows.filter(({ days }) => days >= 0) },
    { title: '지난 시험', items: rows.filter(({ days }) => days < 0).reverse() },
  ]
})

/** 1. 필기·실기의 단원 수와 이 기기에서 완료한 단원 수 계산, 실패하면 진행도만 숨김 */
async function loadProgress(stage) {
  try {
    const subjects = await getStudyMaterials(stage, controller.signal)
    const states = subjects
      .flatMap(({ units }) => units)
      .map((unit) => unitState(auth.user?.id, stage, unit))
    progress.value[stage] = {
      total: states.length,
      done: states.filter((state) => state === 'done').length,
    }
  } catch {
    // 진행도를 몰라도 시험은 열 수 있다.
  }
}

function summary(stage) {
  if (!stage) return '아직 준비한 학습 자료가 없어요'
  const found = progress.value[stage]
  if (!found) return '학습 자료 보기'
  return `${found.total}단원 중 ${found.done}단원 완료`
}

onMounted(() => {
  journal.syncFocusDay()
  void exams.refresh()
  void loadProgress(1)
  void loadProgress(2)
})
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <div class="side-data">
    <p v-if="exams.loading && !exams.items.length" class="journal-empty" role="status">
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
          {{ group.title }}이 없어요.{{ group.upcoming ? ' 계획에서 시험을 추가해 주세요.' : '' }}
        </p>
        <button
          v-for="{ exam, stage, days } in group.items"
          :key="exam.id"
          class="material-exam"
          type="button"
          :disabled="!stage"
          @click="yard.openPanel('material-exam', { exam })"
        >
          <span class="material-exam-name">
            <strong>{{ exam.name }}</strong>
            <span v-if="days >= 0" class="material-dday">{{ days ? `D-${days}` : 'D-Day' }}</span>
            <time v-else :datetime="exam.examDate">{{ exam.examDate }}</time>
          </span>
          <progress
            v-if="progress[stage]?.total"
            :value="progress[stage].done"
            :max="progress[stage].total"
            aria-hidden="true"
          ></progress>
          <small>{{ summary(stage) }}</small>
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
progress {
  display: block;
  width: 100%;
  height: 7px;
  overflow: hidden;
  border: 0;
  border-radius: 4px;
  background: #dcc9a8;
  appearance: none;
}
progress::-webkit-progress-bar {
  background: #dcc9a8;
}
progress::-webkit-progress-value {
  background: #9e3c32;
}
progress::-moz-progress-bar {
  background: #9e3c32;
}
small {
  color: var(--soft);
  font-size: 13px;
}
</style>
