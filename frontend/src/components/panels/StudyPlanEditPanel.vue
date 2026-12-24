<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { createExam, getExams } from '@/api/exams'
import { getExamSchedules, searchStudyTargets } from '@/api/studyAgent'
import { dayFormatter, daysBetween, localDate, shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { STUDY_CODE } from '@/lib/studyMaterial'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 자격증 → 시험 단계(필기·실기) → 시험 일정을 차례로 골라 학습 에이전트의 시험으로 등록한다. */
defineProps(PANEL_PROPS)

const auth = useAuthStore()
const exams = useExamStore()
const yard = useYardStore()
const today = useJournalStore().focusToday()
const STEPS = [
  { label: '자격증', title: '어떤 자격증을 준비하나요?' },
  { label: '시험 단계', title: '어느 시험을 준비하나요?' },
  { label: '시험 일정', title: '언제 시험을 보나요?' },
]
const step = ref(0)
const heading = ref(null)
// 정보처리기사가 아닌 자격증을 이름으로 찾는 중인지
const other = ref(false)
const query = ref('')
const results = ref([])
// 검색 상태: '' 입력 전, searching, found(결과 표시), failed
const searchState = ref('')
const target = ref(null)
const periods = ref([])
const state = ref('')
const unavailable = ref(false)
const chosen = ref('')
const stage = ref(null)
const directDate = ref('')
const making = ref(false)
const notice = ref('')
const controller = new AbortController()
let searchTimer = null
let requests = null

const supported = computed(() => target.value?.code === STUDY_CODE)

const examName = computed(() => [target.value?.name, stage.value?.label].filter(Boolean).join(' '))
/** 단계 표시에 함께 보일 고른 값 */
const answers = computed(() => [target.value?.name, stage.value?.label])

/** 고른 시험 단계의 오늘 이후 회차를 시험일 순서로 (단계 정보가 없는 자격증은 모든 회차) */
const options = computed(() =>
  (state.value === 'ready' ? periods.value : [])
    .filter((item) => (!stage.value || item.stage === stage.value.seq) && item.start > today)
    .map((item) => ({
      ...item,
      name: examName.value,
      key: `${item.stage}-${item.round}-${item.start}`,
      days: daysBetween(today, item.start),
      saved: findSaved(exams.studyItems, { ...item, name: examName.value }),
    }))
    .sort((left, right) => left.days - right.days),
)
/** 등록할 시험: 고른 회차, 다음 회차가 없으면 직접 넣은 시험일 */
const selected = computed(() => {
  if (options.value.length) return options.value.find(({ key }) => key === chosen.value)
  if (state.value !== 'ready' || !directDate.value || directDate.value <= today) return null
  const direct = { name: examName.value, start: directDate.value, end: directDate.value }
  return { ...direct, saved: findSaved(exams.studyItems, direct) }
})
const action = computed(() => {
  if (making.value) return '추가하고 있어요…'
  if (!selected.value?.saved) return '이 시험 추가하기'
  return supported.value ? '비법 노트 보기' : '이미 추가한 시험이에요'
})

/** 1. 학습 에이전트에서 추가한 시험 중 이름이 같고 시험일이 그 회차의 시험 기간 안인 시험 */
function findSaved(items, { name, start, end }) {
  return items.find(
    (exam) =>
      exam.studyAgent && exam.name === name && exam.examDate >= start && exam.examDate <= end,
  )
}

function period(from, to) {
  const [first, last] = [from, to].map((day) => dayFormatter.format(localDate(day)))
  return first === last ? first : `${first} ~ ${last}`
}

/** 1. 이전 검색과 일정 요청을 취소하고 새 요청의 신호 반환 */
function nextSignal() {
  window.clearTimeout(searchTimer)
  requests?.abort()
  requests = new AbortController()
  return requests.signal
}

/** 1. 이름을 고치면 고른 자격증을 비우고, 입력을 멈춘 뒤 0.25초 후 검색 */
function onInput(event) {
  const signal = nextSignal()
  // 한글은 조합 중에도 바로 찾도록 v-model 대신 입력값을 읽는다.
  query.value = event.target.value
  target.value = null
  stage.value = null
  results.value = []
  state.value = ''
  notice.value = ''
  searchState.value = query.value.trim() ? 'searching' : ''
  if (searchState.value) searchTimer = window.setTimeout(() => findTargets(signal), 250)
}

async function findTargets(signal) {
  try {
    const found = await searchStudyTargets(query.value.trim(), signal)
    if (signal.aborted) return
    results.value = found
    searchState.value = 'found'
  } catch {
    if (!signal.aborted) searchState.value = 'failed'
  }
}

/** 1. 다음 단계의 제목으로 초점을 옮겨 맨 위부터 보이기 */
async function go(next) {
  step.value = next
  notice.value = ''
  await nextTick()
  heading.value?.focus()
}

/** 1. 시험 단계가 없거나 하나뿐인 자격증은 고르지 않고 일정으로 이동 */
function choose(item) {
  target.value = item
  stage.value = null
  void loadSchedules()
  if (item.stages.length > 1) void go(1)
  else chooseStage(item.stages[0] ?? null)
}

/** 1. 학습 자료가 있는 정보처리기사의 시험 단계를 받아 바로 고르기 */
async function chooseReady() {
  const signal = nextSignal()
  other.value = false
  query.value = ''
  results.value = []
  notice.value = ''
  searchState.value = 'searching'
  try {
    const found = await searchStudyTargets('정보처리기사', signal)
    if (signal.aborted) return
    searchState.value = ''
    choose(found.find(({ code }) => code === STUDY_CODE))
  } catch {
    if (!signal.aborted) searchState.value = 'failed'
  }
}

function chooseOther() {
  nextSignal()
  searchState.value = ''
  target.value = null
  stage.value = null
  other.value = true
}

function chooseStage(item) {
  stage.value = item
  chosen.value = ''
  directDate.value = ''
  void go(2)
}

function previous() {
  void go(step.value === 2 && target.value.stages.length < 2 ? 0 : step.value - 1)
}

/** 1. 고른 자격증의 회차별 일정 불러오기 */
async function loadSchedules() {
  const signal = nextSignal()
  chosen.value = ''
  directDate.value = ''
  state.value = 'loading'
  try {
    const result = await getExamSchedules(target.value.code, signal)
    if (signal.aborted) return
    periods.value = result.periods
    unavailable.value = result.unavailable
    state.value = 'ready'
  } catch {
    if (!signal.aborted) state.value = 'failed'
  }
}

/**
 * 시험 추가
 * 1. 같은 회차의 내 시험이 있으면 그대로 쓰고 없으면 시험 기간 첫날로 등록
 * 2. 정보처리기사는 비법 노트로, 학습 자료가 없는 시험은 계획 목록으로 이동
 * 3. 실패하면 고른 시험을 그대로 두고 이유 안내
 */
async function submit() {
  const found = selected.value
  if (!found || making.value) return
  const { signal } = controller
  const owner = auth.user?.id
  const request = { signal, timeout: 10000 }
  notice.value = ''
  making.value = true
  try {
    const exam =
      findSaved(await getExams(request), found) ??
      (await createExam(
        { name: found.name, examDate: found.start, subjectIds: [], studyAgent: true },
        request,
      ))
    if (signal.aborted || auth.user?.id !== owner) return
    exams.updateCached(owner, exam.id, exam)
    if (supported.value) yard.openPanel('study-note', { exam })
    else yard.openPanel('study-agent')
  } catch (cause) {
    if (signal.aborted) return
    notice.value = errorMessage(cause, '시험을 추가하지 못했어요. 다시 시도해 주세요.')
    making.value = false
  }
}

onMounted(() => void exams.refresh())
onBeforeUnmount(() => {
  window.clearTimeout(searchTimer)
  requests?.abort()
  controller.abort()
})
</script>

<template>
  <div class="agent-layout side-data">
    <ol class="agent-steps plan-steps" aria-label="시험 고르는 순서">
      <li
        v-for="(item, position) in STEPS"
        :key="item.label"
        :class="{ current: position === step, passed: position < step }"
        :aria-current="position === step ? 'step' : null"
      >
        <span>{{ position + 1 }}</span>
        <em class="agent-step-name">
          {{ item.label }}
          <strong v-if="position < step">{{ answers[position] }}</strong>
        </em>
      </li>
    </ol>

    <section class="agent-scroll" aria-labelledby="agent-form-title">
      <h3 id="agent-form-title" ref="heading" tabindex="-1">{{ STEPS[step].title }}</h3>
      <form id="agent-form" class="agent-form" :inert="making" @submit.prevent="submit">
        <template v-if="step === 0">
          <div class="agent-fields" role="group" aria-label="자격증 고르기">
            <button
              type="button"
              class="agent-field"
              data-target="ready"
              :aria-pressed="String(supported && !other)"
              @click="chooseReady"
            >
              <strong>정보처리기사</strong>
              <small>비법 노트와 학습 자료가 있어요</small>
            </button>
            <button
              type="button"
              class="agent-field"
              data-target="other"
              :aria-pressed="String(other)"
              @click="chooseOther"
            >
              <strong>다른 자격증</strong>
              <small>이름으로 찾아 시험일만 추가해요</small>
            </button>
          </div>
          <div v-if="other" class="agent-target">
            <label class="schedule-field">
              자격증 이름
              <input
                :value="query"
                name="target"
                maxlength="40"
                autocomplete="off"
                placeholder="예: 건축기사, 세무사"
                @input="onInput"
              />
            </label>
            <ul v-if="results.length" class="agent-target-results" aria-label="자격증 검색 결과">
              <li v-for="item in results" :key="item.code">
                <button type="button" :data-target-code="item.code" @click="choose(item)">
                  <strong>{{ item.name }}</strong>
                  <small>{{ [item.grade, item.field].filter(Boolean).join(' · ') }}</small>
                  <span v-if="item.code === STUDY_CODE" class="agent-tag">학습 자료 있음</span>
                </button>
              </li>
            </ul>
          </div>
          <p class="agent-target-note" role="status">
            <template v-if="searchState === 'searching'">자격증을 찾고 있어요.</template>
            <template v-else-if="searchState === 'failed'"
              >자격증을 불러오지 못했어요. 잠시 뒤 다시 시도해 주세요.</template
            >
            <template v-else-if="searchState === 'found' && !results.length"
              >이 이름의 국가자격이 없어요. 다른 이름으로 찾아 주세요.</template
            >
          </p>
        </template>

        <div v-else-if="step === 1" class="agent-fields" role="group" aria-label="시험 단계 고르기">
          <button
            v-for="item in target.stages"
            :key="item.seq"
            type="button"
            class="agent-field"
            :data-stage="item.seq"
            :aria-pressed="String(stage?.seq === item.seq)"
            @click="chooseStage(item)"
          >
            <strong>{{ item.label }}</strong>
            <small>{{ item.format }}</small>
          </button>
        </div>

        <template v-else>
          <p v-if="state === 'loading'" role="status">시험 일정을 불러오고 있어요.</p>
          <p v-else-if="state === 'failed'" role="alert">
            시험 일정을 불러오지 못했어요.
            <button class="side-text-button" type="button" @click="loadSchedules">
              다시 불러오기
            </button>
          </p>
          <template v-else>
            <template v-if="options.length">
              <p v-if="unavailable" class="agent-note" role="status">
                최신 일정을 확인하지 못해 전에 받아 둔 일정을 보여 드려요.
              </p>
              <ul class="exam-rows" aria-label="시험 회차">
                <li v-for="option in options" :key="option.key">
                  <button
                    type="button"
                    :aria-pressed="String(option.key === chosen)"
                    @click="chosen = option.key"
                  >
                    <span>
                      <strong>{{ period(option.start, option.end) }}</strong>
                      <small v-if="option.saved" class="agent-tag">추가됨</small>
                      <b>D-{{ option.days }}</b>
                    </span>
                    <small>
                      {{ option.round }}
                      <template v-if="option.registerStart">
                        · 접수 {{ period(option.registerStart, option.registerEnd)
                        }}{{ option.registerEnd < today ? ' (마감)' : '' }}
                      </template>
                    </small>
                  </button>
                </li>
              </ul>
              <p class="agent-target-note">시험 기간이 여러 날이면 첫날을 시험일로 등록해요.</p>
            </template>
            <label v-else class="schedule-field">
              {{
                unavailable
                  ? '시험 일정을 확인하지 못했어요. 시험일을 직접 넣어 주세요.'
                  : '아직 발표된 다음 회차가 없어요. 시험일을 직접 넣어 주세요.'
              }}
              <input v-model="directDate" type="date" name="examDate" :min="shiftDate(today, 1)" />
            </label>
            <p v-if="!supported" class="agent-note">
              비법 노트와 학습 자료는 아직 정보처리기사만 있어요. 이 시험은 내 시험에 추가만 할 수
              있어요.
            </p>
          </template>
        </template>
      </form>
    </section>
    <p v-if="notice" class="agent-note" role="alert">{{ notice }}</p>
    <div v-if="step" class="schedule-actions agent-actions">
      <button class="quiet-button" type="button" :disabled="making" @click="previous">이전</button>
      <button
        v-if="step === 2"
        class="primary"
        type="submit"
        form="agent-form"
        :disabled="!selected || making || (selected.saved && !supported)"
      >
        {{ action }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.plan-steps {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.plan-steps strong {
  display: block;
  color: var(--cinnabar);
}
.agent-scroll h3:focus {
  outline: none;
}
.side-data .agent-field:hover {
  background: #fff1e2;
}
.side-data .agent-field[aria-pressed='true'] {
  border: 2px solid #9e3c32;
  background: #fff1e2;
}
.agent-target-note:empty {
  display: none;
}
.exam-rows {
  margin: 0;
  padding: 0;
  overflow: hidden;
  border: 1px solid #c7a46b;
  border-radius: 6px;
  background: #fff;
  list-style: none;
}
.exam-rows li + li {
  border-top: 1px solid var(--line);
}
.side-data .exam-rows button {
  position: relative;
  display: grid;
  gap: 2px;
  width: 100%;
  padding: 10px 14px;
  border: 0;
  border-radius: 0;
  background: transparent;
  text-align: left;
}
.side-data .exam-rows button:hover {
  background: #fff1e2;
}
.side-data .exam-rows button[aria-pressed='true'] {
  background: #fff1e2;
  box-shadow: inset 4px 0 0 #9e3c32;
}
.side-data .exam-rows button:focus-visible {
  outline: 2px solid #9e3c32;
  outline-offset: -2px;
}
.exam-rows span {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 2px 8px;
  padding-right: 52px;
}
.exam-rows strong {
  font-size: 16px;
}
.exam-rows b {
  position: absolute;
  top: 10px;
  right: 14px;
  color: var(--cinnabar);
}
.exam-rows small:not(.agent-tag) {
  color: var(--soft);
  font-size: 13px;
}
.primary:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
