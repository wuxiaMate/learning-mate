<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { deleteExam } from '@/api/exams'
import { daysBetween } from '@/lib/dates'
import { examStage } from '@/lib/studyMaterial'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 학습 에이전트에서 추가한 시험의 계획 목록. 학습 자료가 없는 시험은 날짜만 보여 준다. */
const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const yard = useYardStore()

const plans = computed(() => {
  const today = journal.focusToday()
  return exams.studyItems
    .filter((exam) => exam.examDate >= today)
    .map((exam) => ({
      exam,
      ready: examStage(exam.name) > 0,
      days: daysBetween(today, exam.examDate),
    }))
    .sort((left, right) => left.days - right.days || left.exam.id.localeCompare(right.exam.id))
})

// 포기할지 묻고 있는 시험
const asking = ref('')
const removing = ref(false)
const error = ref('')

/** 1. 확인 칸을 열고, 실수로 누르지 않도록 '계속 준비하기'로 초점 이동 */
async function askGiveUp(id) {
  asking.value = id
  error.value = ''
  await nextTick()
  document.querySelector('[data-keep-exam]')?.focus()
}

/** 1. 내 시험에서 삭제하고 목록에서 빼기, 이미 삭제된 시험이면 목록만 갱신 */
async function giveUp(id) {
  const owner = auth.user?.id
  removing.value = true
  error.value = ''
  try {
    await deleteExam(id)
    exams.updateCached(owner, id)
    asking.value = ''
  } catch (cause) {
    if (errorCode(cause) === 'EXAM_NOT_FOUND') {
      asking.value = ''
      void exams.refresh()
    } else error.value = errorMessage(cause, '시험을 삭제하지 못했어요. 다시 시도해 주세요.')
  } finally {
    removing.value = false
  }
}

onMounted(() => {
  journal.syncFocusDay()
  void exams.refresh()
})
</script>

<template>
  <div class="agent-layout side-data">
    <button class="quiet-button" type="button" @click="yard.openPanel('exams')">시험 일정</button>
    <p v-if="exams.loading && !exams.studyItems.length" class="journal-empty" role="status">
      계획을 불러오는 중이에요.
    </p>
    <div v-else-if="exams.error">
      <p class="hint" role="alert">{{ exams.error }}</p>
      <button class="side-text-button" type="button" @click="exams.refresh()">다시 불러오기</button>
    </div>
    <template v-else>
      <p v-if="!plans.length" class="journal-empty">
        아직 만든 계획이 없어요. 시험을 고르면 공부법과 학습 자료를 보여 드려요.
      </p>
      <article v-for="{ exam, ready, days } in plans" :key="exam.id" class="study-plan">
        <button
          class="study-plan-open"
          type="button"
          :disabled="!ready"
          @click="yard.openPanel('material-exam', { exam })"
        >
          <span>
            <strong>{{ exam.name }}</strong>
            <b>{{ days ? `D-${days}` : 'D-Day' }}</b>
          </span>
          <small>시험일 {{ exam.examDate }}{{ ready ? '' : ' · 학습 자료 준비 중' }}</small>
        </button>
        <div v-if="asking === exam.id" class="schedule-delete study-plan-ask" role="group">
          <p>
            {{ exam.name }} 준비를 포기할까요?<br />
            <small>내 시험에서 삭제돼요. 연결된 계획과 수련록은 남아요.</small>
          </p>
          <p v-if="error" role="alert">{{ error }}</p>
          <button
            class="quiet-button"
            type="button"
            data-keep-exam
            :disabled="removing"
            @click="asking = ''"
          >
            계속 준비하기
          </button>
          <button class="primary" type="button" :disabled="removing" @click="giveUp(exam.id)">
            {{ removing ? '삭제하는 중…' : '포기하기' }}
          </button>
        </div>
        <button
          v-else
          class="side-text-button study-plan-quit"
          type="button"
          :aria-label="`${exam.name} ${exam.examDate} 포기하기`"
          :disabled="removing"
          @click="askGiveUp(exam.id)"
        >
          포기하기
        </button>
      </article>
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
.study-plan {
  display: grid;
  overflow: hidden;
  border: 1px solid #c7a46b;
  border-radius: 6px;
  background: #fffaf0;
}
.side-data .study-plan-open {
  display: grid;
  gap: 6px;
  width: 100%;
  padding: 12px 14px 4px;
  border: 0;
  color: var(--paper);
  background: none;
  text-align: left;
}
.side-data .study-plan-open:hover:enabled {
  background: #fff1e2;
}
.side-data .study-plan-open:disabled {
  opacity: 1;
  cursor: default;
}
.side-data .study-plan-quit {
  justify-self: end;
  min-height: 36px;
  margin-right: 8px;
  color: var(--soft);
  font-size: 13px;
}
.side-data .study-plan-quit:hover {
  color: #873a2e;
}
.study-plan-ask {
  margin: 0 14px;
  padding-bottom: 10px;
}
.study-plan-ask p {
  flex-basis: 100%;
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
