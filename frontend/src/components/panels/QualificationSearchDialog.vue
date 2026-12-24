<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'
import { errorMessage } from '@/api/errors'
import { createExam, getExams } from '@/api/exams'
import { searchExamSchedules } from '@/api/qualifications'
import { dayFormatter, localDate } from '@/lib/dates'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'

const emit = defineEmits(['close', 'added'])
const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const titleId = useId()
const dialog = ref(null)
const keyword = ref('')
const today = journal.focusToday()
const thisYear = Number(today.slice(0, 4))
const years = [thisYear, thisYear + 1]
const year = ref(thisYear + 1)
const results = ref(null)
const searched = ref({})
const searching = ref(false)
const saving = ref(false)
const error = ref('')
const pending = ref(null)
const STAGES = [
  ['written', '필기'],
  ['practical', '실기'],
]
let active = true

onMounted(() => dialog.value.showModal())
onBeforeUnmount(() => (active = false))

const pendingLabel = computed(() =>
  pending.value ? dayFormatter.format(localDate(pending.value.examDate)) : '',
)

function period(from, to) {
  if (!from) return '-'
  const short = (day) => day.slice(5).replace('-', '.')
  return to && to !== from ? `${short(from)} ~ ${short(to)}` : short(from)
}

function stagesOf(item) {
  return STAGES.filter(([stage]) => item[stage])
}

/**
 * 시험일정 검색
 * 1. 빈 검색어면 안내 후 중단
 * 2. 서버(큐넷 연동)에서 종목·연도로 회차 목록 조회
 * 3. 오류 발생 시 결과를 비우고 재시도 안내
 */
async function search(value = keyword.value) {
  keyword.value = value
  const query = value.trim()
  error.value = ''
  pending.value = null
  if (!query) {
    error.value = '찾을 자격 종목을 입력해 주세요.'
    return
  }
  searching.value = true
  try {
    const condition = { keyword: query, year: year.value }
    const found = await searchExamSchedules(condition)
    if (active) {
      searched.value = condition
      results.value = found
    }
  } catch (cause) {
    if (active) {
      results.value = null
      error.value = errorMessage(cause, '시험 일정을 불러오지 못했어요.')
    }
  } finally {
    searching.value = false
  }
}

function choose(item, stage, label) {
  pending.value = {
    name: `${item.qualificationName} ${label}`,
    round: item.round,
    examDate: item[stage].examStart,
  }
}

/**
 * 고른 회차를 내 시험으로 등록
 * 1. 내 시험을 새로 조회해 이름과 날짜가 같은 시험이 있으면 안내 후 중단
 * 2. 시험 이름(종목 + 필기/실기)과 시험 시작일로 등록 요청
 * 3. 시험 목록 캐시 갱신 후 창 닫기
 * 4. 오류 발생 시 확인 상태를 유지하고 안내
 */
async function confirmAdd() {
  if (saving.value || !pending.value) return
  saving.value = true
  error.value = ''
  const owner = auth.user?.id
  const { name, examDate } = pending.value
  try {
    const mine = await getExams()
    if (mine.some((exam) => exam.name === name && exam.examDate === examDate)) {
      if (active) error.value = '이미 내 시험에 있어요.'
      return
    }
    const saved = await createExam({ name, examDate, subjectIds: [] })
    exams.updateCached(owner, saved.id, saved)
    if (active) emit('added', saved)
  } catch (cause) {
    if (active) error.value = errorMessage(cause, '시험을 추가하지 못했어요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Teleport to="body">
    <dialog
      ref="dialog"
      class="panel qualification-dialog"
      :aria-labelledby="titleId"
      @cancel.prevent="emit('close')"
    >
      <div class="panel-fabric" aria-hidden="true"></div>
      <header class="panel-heading">
        <h2 :id="titleId">국가자격 시험일정</h2>
        <button class="close-button" type="button" aria-label="창 닫기" @click="emit('close')">
          ×
        </button>
      </header>
      <div class="panel-content">
        <p class="qualification-source">한국산업인력공단 큐넷 · 정보처리기사 정기 시험</p>
        <form class="qualification-search" role="search" @submit.prevent="search()">
          <label class="schedule-field">
            자격 종목
            <input
              v-model="keyword"
              name="keyword"
              type="search"
              placeholder="예: 정보처리기사"
              autofocus
            />
          </label>
          <label class="schedule-field">
            연도
            <select v-model="year" name="year">
              <option v-for="item in years" :key="item" :value="item">{{ item }}년</option>
            </select>
          </label>
          <button class="primary" type="submit" :disabled="searching">
            {{ searching ? '찾는 중…' : '검색' }}
          </button>
        </form>
        <div class="qualification-quick" aria-label="자주 찾는 종목">
          <button
            class="side-text-button"
            type="button"
            :disabled="searching"
            @click="search('정보처리기사')"
          >
            정보처리기사
          </button>
        </div>
        <p v-if="error" class="hint" role="alert">{{ error }}</p>
        <p v-if="searching" class="journal-empty" role="status">시험 일정을 찾는 중이에요.</p>
        <p v-else-if="results && !results.length" class="journal-empty">
          {{ searched.year }}년 '{{ searched.keyword }}' 시험 일정이 없어요. 지금은 정보처리기사만
          찾을 수 있어요.
        </p>
        <ul v-else-if="results" class="qualification-results">
          <li v-for="item in results" :key="item.id" class="qualification-round">
            <div class="qualification-round-title">
              <strong>{{ item.qualificationName }}</strong>
              <span>{{ item.round }}</span>
            </div>
            <table>
              <thead>
                <tr>
                  <th scope="col">구분</th>
                  <th scope="col">원서 접수</th>
                  <th scope="col">시험</th>
                  <th scope="col">합격 발표</th>
                  <th scope="col"><span class="visually-hidden">추가</span></th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="[stage, label] in stagesOf(item)" :key="stage">
                  <th scope="row">{{ label }}</th>
                  <td>{{ period(item[stage].registerStart, item[stage].registerEnd) }}</td>
                  <td>{{ period(item[stage].examStart, item[stage].examEnd) }}</td>
                  <td>{{ period(item[stage].passDate) }}</td>
                  <td>
                    <span v-if="item[stage].examStart < today">지난 시험</span>
                    <button
                      v-else
                      class="side-text-button"
                      type="button"
                      :data-qualification-add="`${item.id}-${stage}`"
                      @click="choose(item, stage, label)"
                    >
                      + 내 시험
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </li>
        </ul>
        <div v-if="pending" class="qualification-confirm" role="alertdialog" aria-live="polite">
          <p>
            <strong>{{ pending.name }}</strong
            >을(를) {{ pendingLabel }} 시험으로 추가할까요?
          </p>
          <small
            >{{ pending.round }} · 시험 기간 첫날로 D-Day를 세요. 연결 과목은 시험 수정에서 고를 수
            있어요.</small
          >
          <div class="schedule-actions">
            <button class="quiet-button" type="button" :disabled="saving" @click="pending = null">
              취소
            </button>
            <button class="primary" type="button" :disabled="saving" @click="confirmAdd">
              {{ saving ? '추가 중…' : '추가' }}
            </button>
          </div>
        </div>
      </div>
    </dialog>
  </Teleport>
</template>

<style scoped>
.qualification-results {
  position: relative;
}

@media (max-width: 430px) {
  .qualification-round td:not(:last-child) {
    white-space: normal;
  }
}
</style>
