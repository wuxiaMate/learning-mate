<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { createExam, deleteExam, updateExam } from '@/api/exams'
import { EXAM_NAME_MAX } from '@/lib/inputLimits'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, default: null } })
const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const subjects = useSubjectStore()
const yard = useYardStore()
const owner = auth.user?.id
const panelKey = yard.panel.key
const item = props.exam
const name = ref(item?.name ?? '')
const examDate = ref(item?.examDate ?? journal.focusToday())
const subjectIds = ref([...(item?.subjectIds ?? [])])
const error = ref('')
const saving = ref(false)
const confirming = ref(false)
const continueButton = ref(null)
const deleteButton = ref(null)

onMounted(subjects.refresh)

function openList() {
  yard.openPanel('taxonomy', { tab: 'exams' })
}

/**
 * 시험 등록·수정 또는 숨김 삭제 요청
 * 1. 필수 입력과 이름 길이 검증
 * 2. 같은 계정의 목록을 갱신하고 시험 탭으로 복귀
 * 3. 오류 발생 시 입력을 보존하고 안내
 */
async function apply(remove = false) {
  if (saving.value) return
  error.value = ''
  const normalized = name.value.trim()
  if (!remove && (!normalized || Array.from(normalized).length > EXAM_NAME_MAX)) {
    error.value = '시험 이름을 1~40자로 입력해 주세요.'
    return
  }
  saving.value = true
  try {
    let saved
    if (remove) {
      await deleteExam(item.id)
    } else {
      const availableIds = new Set(subjects.items.map((subject) => subject.id))
      const draft = {
        name: normalized,
        examDate: examDate.value,
        subjectIds: subjects.error
          ? [...subjectIds.value]
          : subjectIds.value.filter((id) => availableIds.has(id)),
      }
      saved = item ? await updateExam(item.id, draft) : await createExam(draft)
    }
    if (auth.user?.id !== owner) return
    exams.updateCached(owner, saved?.id ?? item.id, saved)
    if (yard.panel.open && yard.panel.key === panelKey) openList()
  } catch (cause) {
    error.value = errorMessage(cause, '시험 변경을 저장하지 못했어요.')
    if (errorCode(cause) === 'SUBJECT_NOT_FOUND') void subjects.refresh()
  } finally {
    saving.value = false
  }
}

async function askDelete() {
  confirming.value = true
  await nextTick()
  continueButton.value?.focus()
}

async function cancelDelete() {
  confirming.value = false
  await nextTick()
  deleteButton.value?.focus()
}
</script>

<template>
  <form class="panel-form" :aria-busy="saving" @submit.prevent="apply()">
    <label class="schedule-field">
      시험 이름
      <input
        v-model="name"
        name="name"
        :maxlength="EXAM_NAME_MAX * 2"
        :disabled="saving"
        data-autofocus
        required
      />
    </label>
    <label class="schedule-field">
      시험 날짜
      <input
        v-model="examDate"
        name="examDate"
        type="date"
        min="1000-01-01"
        max="9999-12-31"
        :disabled="saving"
        required
      />
    </label>
    <fieldset class="exam-subjects" :disabled="saving || subjects.loading">
      <legend>연결 과목 (선택)</legend>
      <p v-if="subjects.loading" class="hint" role="status">과목을 불러오는 중이에요.</p>
      <template v-else>
        <p v-if="subjects.error" class="hint" role="alert">{{ subjects.error }}</p>
        <button
          v-if="subjects.error"
          type="button"
          class="side-text-button"
          @click="subjects.refresh()"
        >
          다시 불러오기
        </button>
        <p v-else-if="!subjects.items.length" class="hint">등록한 과목이 없어요.</p>
        <div v-if="subjects.items.length" class="exam-subject-options">
          <label v-for="subject in subjects.items" :key="subject.id">
            <input v-model="subjectIds" type="checkbox" :value="subject.id" />
            <span>{{ subject.name }}</span>
          </label>
        </div>
      </template>
    </fieldset>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
    <div class="schedule-actions">
      <button
        v-if="item && !confirming"
        ref="deleteButton"
        class="quiet-button"
        type="button"
        :disabled="saving"
        @click="askDelete"
      >
        삭제
      </button>
      <button class="quiet-button" type="button" :disabled="saving" @click="openList">취소</button>
      <button class="primary" type="submit" :disabled="saving || confirming || subjects.loading">
        저장
      </button>
    </div>
    <div v-if="confirming" class="schedule-delete">
      <p>연결된 계획과 수련록에는 시험 이름이 남아요.</p>
      <button
        ref="continueButton"
        class="quiet-button"
        type="button"
        :disabled="saving"
        @click="cancelDelete"
      >
        계속 수정
      </button>
      <button class="primary" type="button" :disabled="saving" @click="apply(true)">
        시험 삭제
      </button>
    </div>
  </form>
</template>

<style scoped>
.exam-subjects {
  min-width: 0;
  margin: 0;
  padding: 8px 12px;
  border: 1px solid var(--line);
}

.exam-subject-options {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 140px), 1fr));
  gap: 6px 12px;
  max-height: 168px;
  overflow-y: auto;
}

.exam-subject-options label {
  display: flex;
  align-items: baseline;
  gap: 6px;
  overflow-wrap: anywhere;
}
</style>
