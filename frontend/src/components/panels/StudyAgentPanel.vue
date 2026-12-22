<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, toRaw, watch } from 'vue'
import { loadDraft, useCurriculumDraft } from '@/composables/useCurriculumDraft'
import { useInformationExam } from '@/composables/useInformationExam'
import CurriculumPreview from './CurriculumPreview.vue'
import StudyProgress from './StudyProgress.vue'
import { errorCode, errorMessage } from '@/api/errors'
import { createStudyCurriculum, searchStudyTargets } from '@/api/studyAgent'
import { WEEKDAYS, localDate, shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  AGENT_FIELDS,
  AGENT_HOURS,
  AGENT_PROGRESS,
  AGENT_REQUEST_MAX,
  agentMaterials,
  buildCurriculum,
  slotKey,
} from '@/lib/studyAgent'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const journal = useJournalStore()
const yard = useYardStore()
const exams = useExamStore()
const subjects = useSubjectStore()
const SCROLLS = ['첫째', '둘째', '셋째', '마지막']
const STEP_TITLES = [
  '무엇을 수련하나요?',
  '목표와 나에 대해 알려 주세요',
  '수련할 시간을 시간표에 칠해 주세요',
  '이번 주 수련 커리큘럼',
]
const today = journal.focusToday()
const panel = ref(null)
let registration = null
const registering = ref(false)
const savingProgress = ref(false)
const step = ref(0)
const notice = ref('')
watch(
  step,
  () => {
    const content = panel.value?.closest('.panel-content')
    if (content) content.scrollTop = 0
  },
  { flush: 'post' },
)
const answers = reactive({
  field: '',
  target: '',
  targetCode: null,
  stage: null,
  request: '',
  startDate: shiftDate(journal.focusToday(), 1),
})
const {
  active: information,
  options: examOptions,
  mode: studyMode,
  date: examDate,
  saved: savedExam,
  loading: loadingDates,
  unavailable,
  manual,
  register,
} = useInformationExam(answers, today)
const slots = ref(new Set())
let painting = null
let touchInput = false

const field = computed(() => AGENT_FIELDS.find((item) => item.id === answers.field))
const targetLabel = computed(() =>
  answers.field === 'growth'
    ? '키우고 싶은 습관'
    : answers.field === 'ncs'
      ? '집중할 영역'
      : '시험 종류',
)
const eligibleSlots = computed(() => {
  if (!information.value || !examDate.value || !answers.startDate) return slots.value
  const first = (localDate(answers.startDate).getDay() + 6) % 7
  return new Set(
    [...slots.value].filter(
      (key) =>
        shiftDate(answers.startDate, (Number(key.split('-')[0]) - first + 7) % 7) < examDate.value,
    ),
  )
})
const missingAnswer = computed(() => {
  if (!answers.target.trim()) return targetLabel.value + '을 입력해 주세요.'
  if (stages.value.length > 1 && !answers.stage) return '시험 단계를 선택해 주세요.'
  if (information.value && !studyMode.value) return '개념 또는 모의고사를 선택해 주세요.'
  if (information.value && manual.value && !examDate.value)
    return '응시일을 입력하거나 날짜 미정을 선택해 주세요.'
  if (information.value && examDate.value && examDate.value <= today)
    return '오늘 이후의 응시일을 선택해 주세요.'
  return ''
})
const canNext = computed(() => {
  if (registering.value || savingProgress.value) return false
  if (step.value === 0) return Boolean(answers.field)
  if (step.value === 1) return !missingAnswer.value
  if (information.value && examDate.value && !savedExam.value) return false
  return (
    eligibleSlots.value.size > 0 &&
    answers.startDate >= today &&
    answers.startDate <= shiftDate(today, 30)
  )
})
const slotDays = computed(() => new Set([...slots.value].map((key) => key.split('-')[0])).size)

onMounted(() => {
  void exams.refresh()
  void subjects.refresh()
  void restoreDraft()
})

function chooseDate(date, direct = false) {
  manual.value = direct
  examDate.value = date
}

function chooseField(id) {
  if (answers.field !== id) clearTarget()
  answers.field = id
}

// ------------------------------------------------------------
// 1. 둘째 두루마리: 자격증 종목 검색
// ------------------------------------------------------------

const results = ref([])
const searching = ref(false)
const searchError = ref('')
const chosen = ref(null)
const stages = computed(() => chosen.value?.stages ?? [])
let searchTimer = null
let searchController = null

function clearTarget() {
  answers.target = ''
  answers.targetCode = null
  answers.stage = null
  chosen.value = null
  results.value = []
  searchError.value = ''
}

/**
 * 시험 종류 입력 변경
 * 1. 목록에서 고른 종목과 이름이 달라지면 선택 해제
 * 2. 자격증 분야만 입력을 멈춘 뒤 0.25초 후 서버 검색
 */
function onTargetInput() {
  if (chosen.value && chosen.value.name !== answers.target) {
    chosen.value = null
    answers.targetCode = null
    answers.stage = null
  }
  if (answers.field !== 'cert') return
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(searchTargets, 250)
}

/**
 * 종목 검색
 * 1. 빈 입력이면 결과를 비우고 중단
 * 2. 이전 검색을 취소하고 최신 검색 결과만 반영
 * 3. 오류 시 결과를 비우고 직접 입력으로 진행할 수 있다고 안내
 */
async function searchTargets() {
  const query = answers.target.trim()
  searchController?.abort()
  searchError.value = ''
  if (!query || chosen.value) {
    results.value = []
    return
  }
  const controller = new AbortController()
  searchController = controller
  searching.value = true
  try {
    const found = await searchStudyTargets(query, controller.signal)
    if (searchController === controller) results.value = found
  } catch (cause) {
    if (controller.signal.aborted) return
    results.value = []
    searchError.value = errorMessage(
      cause,
      '종목을 찾지 못했어요. 입력한 이름으로 진행할 수 있어요.',
    )
  } finally {
    if (searchController === controller) searching.value = false
  }
}

/**
 * 검색 결과에서 종목 선택
 * 1. 이름·코드·시험 단계 확정
 * 2. 단계가 하나뿐이면 자동 선택
 */
function chooseTarget(item) {
  chosen.value = item
  answers.target = item.name
  answers.targetCode = item.code
  answers.stage = item.stages.length === 1 ? item.stages[0].seq : null
  results.value = []
}

onBeforeUnmount(() => {
  window.clearTimeout(searchTimer)
  searchController?.abort()
})

// ------------------------------------------------------------
// 2. 셋째 두루마리: 시간표 칠하기
// ------------------------------------------------------------

function setSlot(key, on) {
  const next = new Set(slots.value)
  if (on) next.add(key)
  else next.delete(key)
  slots.value = next
}

/**
 * 시간표 칸 칠하기 시작
 * 1. 누른 칸이 비어 있으면 칠하기, 칠해져 있으면 지우기 모드로 시작
 * 2. 누른 채 다른 칸으로 옮기면 같은 모드로 이어서 적용
 */
function startPaint(key, event) {
  touchInput = event.pointerType === 'touch'
  if (event.button !== 0 || touchInput) return
  event.preventDefault()
  painting = !slots.value.has(key)
  setSlot(key, painting)
  window.addEventListener('pointerup', stopPaint)
  window.addEventListener('pointercancel', stopPaint)
}

function paint(key) {
  if (painting !== null) setSlot(key, painting)
}

function stopPaint() {
  window.removeEventListener('pointerup', stopPaint)
  window.removeEventListener('pointercancel', stopPaint)
  painting = null
}

// 마우스 드래그는 pointerdown에서 처리하고 터치와 키보드는 click에서 처리한다.
function toggleOnClick(key, event) {
  if (event.detail && !touchInput) return
  setSlot(key, !slots.value.has(key))
}

onBeforeUnmount(stopPaint)

// ------------------------------------------------------------
// 3. 마지막 두루마리: 커리큘럼 생성
// ------------------------------------------------------------

const generating = ref(false)
const progress = ref(0)
const progressLabels = computed(() =>
  information.value ? ['시간표 확인', '강의 찾기', '할 일 정리하기'] : AGENT_PROGRESS,
)
const result = ref(null)
const draft = useCurriculumDraft()
const preview = ref(null)
const confirming = ref('')
const savedCount = ref(0)
// 계획을 고치면 이전 안내는 더 이상 맞지 않는다.
watch(
  () => draft.state.requestId,
  () => (notice.value = ''),
)
let progressTimer = null
let generateController = null

const roadmap = computed(() => result.value?.roadmap)
const materials = computed(() => result.value?.materials ?? [])
const stageLabel = computed(
  () => stages.value.find((item) => item.seq === answers.stage)?.label ?? '',
)
const resultNotes = computed(() => {
  const value = result.value
  if (!value) return []
  const notes = []
  if (value.source === 'RULE') notes.push(value.notice || '기본 커리큘럼으로 짰어요.')
  else if (!value.grounded) notes.push('출제기준 없이 일반 원칙으로 짰어요.')
  return notes
})
const examText = computed(() => {
  const value = result.value
  if (value?.exam && value.daysLeft == null) return value.exam.name + ' · ' + value.exam.date
  return value?.exam
    ? `${value.exam.name} · ${value.exam.date} · 시작일 기준 D-${value.daysLeft}`
    : ''
})
const diagnosisText = computed(() => {
  const value = result.value?.diagnosis
  if (!value) return ''
  const parts = []
  if (value.attempts > 0) parts.push(`응시 ${value.attempts}회`)
  if (value.weakSubjects?.length) parts.push(`약한 과목 ${value.weakSubjects.join(', ')}`)
  if (value.note) parts.push(value.note)
  return parts.join(' · ')
})
const insightText = computed(() =>
  [examText.value, diagnosisText.value].filter(Boolean).join(' · '),
)

function nextStep() {
  if (!canNext.value) return
  notice.value = ''
  step.value += 1
  if (step.value === 2 && information.value) void registerExam()
  if (step.value === 3) void generate()
}

// 시간표는 바로 열고, 시험 연결이 끝날 때까지 생성만 보류한다.
async function registerExam() {
  if (registering.value) return
  const controller = new AbortController()
  registration = controller
  registering.value = true
  notice.value = ''
  try {
    await register(controller.signal)
  } catch (cause) {
    if (!controller.signal.aborted) {
      notice.value = errorMessage(cause, '시험을 등록하지 못했어요. 다시 시도해 주세요.')
    }
  } finally {
    if (registration === controller) {
      registration = null
      registering.value = false
    }
  }
}

function cancelRegistration() {
  registration?.abort()
  registration = null
  registering.value = false
}
onBeforeUnmount(cancelRegistration)

/**
 * 커리큘럼 생성 요청
 * 1. 진행 문구를 3초마다 다음 단계로 바꾸며 서버 응답 대기
 * 2. 서버 결과(에이전트 또는 서버의 기본 커리큘럼) 표시
 * 3. 서버에 닿지 못하거나 오류(하루 한도 429 포함)면 화면의 규칙 기반 커리큘럼과 안내로 대신 표시
 */
async function generate() {
  generateController?.abort()
  const controller = new AbortController()
  generateController = controller
  result.value = null
  notice.value = ''
  confirming.value = ''
  savedCount.value = 0
  draft.close()
  generating.value = true
  progress.value = 0
  window.clearInterval(progressTimer)
  progressTimer = window.setInterval(() => {
    progress.value = Math.min(progress.value + 1, progressLabels.value.length - 1)
  }, 3000)
  const target = answers.target.trim()
  try {
    const found = await createStudyCurriculum(
      {
        field: answers.field,
        targetCode: answers.targetCode,
        targetName: target,
        stage: answers.stage,
        studyMode: studyMode.value || null,
        examId: savedExam.value?.id ?? null,
        request: answers.request.trim(),
        startDate: answers.startDate,
        slots: [...eligibleSlots.value],
      },
      controller.signal,
    )
    if (generateController === controller) showResult(found)
  } catch (cause) {
    if (controller.signal.aborted) return
    if (errorCode(cause) === 'STUDY_SLOTS_PASSED') {
      notice.value = errorMessage(cause)
      return
    }
    if (information.value && errorCode(cause) === 'VALIDATION_FAILED') {
      notice.value = '시험일과 시작일을 다시 확인해 주세요.'
      return
    }
    const items = buildCurriculum({
      ...answers,
      target,
      slots: eligibleSlots.value,
      studyMode: studyMode.value,
    })
    if (!items.length) {
      notice.value = '고른 시간에 넣을 계획이 없어요. 이전 두루마리에서 시간을 다시 골라 주세요.'
      return
    }
    showResult({
      source: 'RULE',
      grounded: false,
      exam: savedExam.value && { ...savedExam.value, date: savedExam.value.examDate },
      items,
      materials: agentMaterials(answers.field, target),
      notice:
        errorCode(cause) === 'STUDY_AGENT_LIMIT'
          ? errorMessage(cause)
          : '에이전트에 연결하지 못해 기본 커리큘럼으로 짰어요.',
    })
  } finally {
    if (generateController === controller) {
      generating.value = false
      window.clearInterval(progressTimer)
    }
  }
}

onBeforeUnmount(() => {
  generateController?.abort()
  window.clearInterval(progressTimer)
})

/**
 * 생성 결과를 고칠 수 있는 미리보기로 열기
 * 1. 서버가 진도를 계산한 정보처리기사만 강의·시간 배분을 다시 계산할 수 있음
 * 2. 시험은 단계 계산에 쓴 내 시험, 과목은 시험과 이름이 같은 과목이 있을 때만 연결
 * 3. 창을 닫았다 열어도 이어지도록 입력값과 함께 임시 보관
 */
function showResult(found) {
  result.value = found
  const name = answers.target.trim()
  const examDay = found.exam?.date
  draft.open(found, {
    startDate: answers.startDate,
    lastDate: information.value && examDay ? shiftDate(examDay, -1) : '',
    stage: found.roadmap ? answers.stage : null,
    studyMode: found.roadmap ? studyMode.value : null,
    examId: found.exam?.id ?? null,
    subjectName: subjects.items.some((item) => item.name === name) ? name : null,
  })
  draft.keep(auth.user?.id, {
    answers: { ...answers },
    chosen: toRaw(chosen.value),
    slots: [...slots.value],
    studyMode: studyMode.value,
    examDate: examDate.value,
    manual: manual.value,
    savedExam: toRaw(savedExam.value),
    result: found,
  })
}

/** 1. 같은 탭에 보관한 커리큘럼이 있으면 입력값과 고친 내용까지 이어서 열기 */
async function restoreDraft() {
  const saved = loadDraft(auth.user?.id, today)
  if (!saved) return
  const { page } = saved
  chosen.value = page.chosen
  Object.assign(answers, page.answers)
  // 시험이 바뀌면 시험일과 공부방법을 비우는 감시가 끝난 뒤에 되돌린다.
  await nextTick()
  slots.value = new Set(page.slots)
  studyMode.value = page.studyMode
  examDate.value = page.examDate
  manual.value = page.manual
  savedExam.value = page.savedExam
  result.value = page.result
  draft.restore(saved.state)
  draft.keep(saved.owner, page)
  step.value = 3
}

// ------------------------------------------------------------
// 4. 수련 일정에 담기
// ------------------------------------------------------------

/**
 * 완료 누르기
 * 1. 고치는 중이면 먼저 적용하거나 취소하도록 안내
 * 2. 겹치는 계획이 남아 있으면 담지 않고 첫 번째 겹친 계획을 열어 안내
 * 3. 없으면 담을지 확인
 */
function askSave() {
  notice.value = ''
  if (preview.value?.editing) {
    notice.value = '고치던 계획을 먼저 적용하거나 취소해 주세요.'
    return
  }
  if (draft.conflicted.length) {
    showConflict()
    return
  }
  confirming.value = 'save'
}

function showConflict() {
  notice.value = `${draft.conflicted.length}개 계획이 다른 일정과 겹쳐 아직 담지 않았어요. 시간을 바꾸거나 빼 주세요.`
  void preview.value?.selectPlan(draft.conflicted[0])
}

/** 1. 모든 계획을 한 번에 저장, 실패하면 하나도 담지 않고 이유 안내 */
async function complete() {
  if (draft.busy) return
  notice.value = ''
  const firstDate = draft.plans[0].date
  try {
    savedCount.value = await draft.save()
    yard.schedule.selectedDate = firstDate
    notice.value = `${savedCount.value}개 계획을 수련 일정에 담았어요.`
  } catch (cause) {
    if (errorCode(cause) === 'PLAN_OVERLAP' && draft.conflicted.length) showConflict()
    else notice.value = errorMessage(cause, '계획을 담지 못했어요. 다시 완료를 눌러 주세요.')
  } finally {
    confirming.value = ''
  }
}

/** 1. 고친 내용이 있으면 사라진다고 확인한 뒤 이전 단계로 이동 */
function goBack() {
  if (step.value === 3 && draft.edited && !savedCount.value && confirming.value !== 'back') {
    confirming.value = 'back'
    return
  }
  previous()
}

function previous() {
  cancelRegistration()
  generateController?.abort()
  generateController = null
  window.clearInterval(progressTimer)
  generating.value = false
  step.value -= 1
  notice.value = ''
  result.value = null
  confirming.value = ''
  savedCount.value = 0
  draft.close()
}
</script>

<template>
  <div ref="panel" class="agent-layout side-data">
    <ol class="agent-steps" aria-label="질문 순서">
      <li
        v-for="(label, position) in SCROLLS"
        :key="label"
        :class="{ current: position === step, passed: position < step }"
        :aria-current="position === step ? 'step' : null"
      >
        <span>{{ position + 1 }}</span>
        <em class="agent-step-name">{{ label }}<br />두루마리</em>
      </li>
    </ol>

    <section class="agent-scroll" aria-labelledby="agent-step-title">
      <p class="agent-scroll-label">{{ SCROLLS[step] }} 두루마리</p>
      <h3 id="agent-step-title">{{ STEP_TITLES[step] }}</h3>

      <div v-if="step === 0" class="agent-fields" role="radiogroup" aria-label="수련 분야">
        <button
          v-for="item in AGENT_FIELDS"
          :key="item.id"
          type="button"
          role="radio"
          class="agent-field"
          :data-agent-field="item.id"
          :aria-checked="String(answers.field === item.id)"
          @click="chooseField(item.id)"
        >
          <strong>{{ item.label }}</strong>
          <small>{{ item.note }}</small>
        </button>
      </div>

      <div v-else-if="step === 1" class="agent-form" :inert="savingProgress">
        <div class="agent-target">
          <label class="schedule-field">
            {{ targetLabel }}
            <input
              v-model="answers.target"
              name="target"
              maxlength="40"
              autocomplete="off"
              :placeholder="
                answers.field === 'cert'
                  ? '종목 이름으로 찾기 (예: 정보처리기사, 정처기)'
                  : '직접 입력해 주세요'
              "
              @input="onTargetInput"
            />
          </label>
          <ul
            v-if="answers.field === 'cert' && results.length"
            class="agent-target-results"
            aria-label="종목 검색 결과"
          >
            <li v-for="item in results" :key="item.code">
              <button type="button" :data-target-code="item.code" @click="chooseTarget(item)">
                <strong>{{ item.name }}</strong>
                <small>{{ [item.grade, item.field].filter(Boolean).join(' · ') }}</small>
                <span v-if="item.agentReady" class="agent-tag">에이전트 맞춤</span>
              </button>
            </li>
          </ul>
          <p v-if="answers.field === 'cert'" class="agent-target-note" role="status">
            <template v-if="searching">종목을 찾는 중이에요…</template>
            <template v-else-if="searchError">{{ searchError }}</template>
            <template v-else-if="chosen">
              {{ chosen.name }} · {{ chosen.kind }}
              <span v-if="chosen.agentReady" class="agent-tag">에이전트 맞춤</span>
            </template>
            <template v-else-if="answers.target.trim() && !results.length">
              목록에 없으면 입력한 이름으로 일반 원칙에 맞춰 짜요.
            </template>
            <template v-else>한국산업인력공단 국가자격 종목에서 찾아요.</template>
          </p>
        </div>
        <fieldset v-if="stages.length > 1" class="agent-choice">
          <legend>어느 시험을 준비하나요</legend>
          <label v-for="item in stages" :key="item.seq">
            <input v-model="answers.stage" type="radio" name="stage" :value="item.seq" />{{
              item.label
            }}
            <small v-if="item.format">{{ item.format }}</small>
          </label>
        </fieldset>
        <template v-if="information && answers.stage">
          <fieldset class="agent-choice">
            <legend>어떻게 공부할까요?</legend>
            <label v-for="mode in ['개념', '모의고사']" :key="mode">
              <input v-model="studyMode" type="radio" name="studyMode" :value="mode" />{{ mode }}
            </label>
          </fieldset>
          <StudyProgress :stage="answers.stage" @saving="savingProgress = $event" />
          <fieldset class="agent-choice agent-exams">
            <legend>{{ stageLabel }} 시험일</legend>
            <small v-if="loadingDates" role="status">큐넷 일정을 확인하고 있어요.</small>
            <small v-else-if="unavailable"
              >큐넷 일정을 갱신하지 못했어요. 응시일을 직접 입력할 수 있어요.</small
            >
            <small v-else-if="!examOptions.length"
              >조회된 다음 회차가 없어요. 응시일을 직접 입력할 수 있어요.</small
            >
            <label v-for="([date, label], i) in examOptions" :key="date">
              <input
                type="radio"
                name="exam"
                :checked="!manual && examDate === date"
                @change="chooseDate(date)"
              />
              {{ date }}{{ label === '내 시험' ? ' · ' : '' }}{{ label }}
              <span v-if="i === 0" class="agent-tag">가장 가까운 시험</span>
            </label>
            <label
              ><input
                type="radio"
                name="exam"
                :checked="manual"
                @change="chooseDate('', true)"
              />직접 입력</label
            >
            <input
              v-if="manual"
              v-model="examDate"
              type="date"
              aria-label="응시일"
              :min="shiftDate(today, 1)"
            />
            <label
              ><input
                type="radio"
                name="exam"
                :checked="!manual && !examDate"
                @change="chooseDate('')"
              />날짜 미정</label
            >
            <small
              >다음으로 넘어가면 선택한 날짜가 내 시험에 등록돼요.
              <template v-if="answers.stage === 1"
                >필기는 기간 첫날을 기준으로 해요. 응시일이 정해졌다면 직접 입력하세요.</template
              >
              <a
                href="https://www.q-net.or.kr/cst003.do?artlSeq=5283125&amp;boardId=Q001&amp;gSite=Q&amp;id=cst00302"
                target="_blank"
                rel="noopener noreferrer"
                >큐넷 2027년 시행계획</a
              >
            </small>
          </fieldset>
        </template>
        <label class="schedule-field agent-request">
          <span>에이전트에게 요청하기 <small>(선택)</small></span>
          <textarea
            v-model="answers.request"
            name="request"
            rows="4"
            :maxlength="AGENT_REQUEST_MAX"
            placeholder="예: 필기 두 번 떨어졌고 데이터베이스가 약해요. 주말은 가볍게 짜 주세요."
          ></textarea>
          <small
            >{{ answers.request.length }}/{{ AGENT_REQUEST_MAX }}자 · 응시 이력, 약한 과목, 바라는
            점을 적으면 반영해요. 민감한 개인정보는 적지 마세요.</small
          >
        </label>
      </div>

      <div v-else-if="step === 2" class="agent-timetable">
        <p class="agent-timetable-note">
          <template v-if="savedExam"
            >내 시험 · {{ savedExam.name }} {{ savedExam.examDate }}<br
          /></template>
          수련할 시간을 한 칸씩 눌러 선택하세요. 마우스는 여러 칸을 끌어 선택할 수 있어요.
        </p>
        <div class="agent-timetable-scroll">
          <table class="agent-grid" aria-label="주간 수련 가능 시간">
            <thead>
              <tr>
                <th scope="col">시간</th>
                <th v-for="day in WEEKDAYS" :key="day" scope="col">{{ day }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="hour in AGENT_HOURS" :key="hour">
                <th scope="row">{{ String(hour).padStart(2, '0') }}:00</th>
                <td v-for="(day, weekday) in WEEKDAYS" :key="day">
                  <button
                    type="button"
                    class="agent-slot"
                    :data-slot="slotKey(weekday, hour)"
                    :aria-pressed="String(slots.has(slotKey(weekday, hour)))"
                    :aria-label="`${day}요일 ${hour}시`"
                    @pointerdown="startPaint(slotKey(weekday, hour), $event)"
                    @pointerenter="paint(slotKey(weekday, hour))"
                    @click="toggleOnClick(slotKey(weekday, hour), $event)"
                  ></button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="eligibleSlots.size < slots.size" class="hint" role="status">
          시험일 이후와 당일을 제외한 {{ eligibleSlots.size }}시간만 계획에 포함돼요.
        </p>
        <div class="agent-timetable-summary">
          <p role="status">
            <strong>{{ slots.size }}칸</strong> 선택 · 주 {{ eligibleSlots.size }}시간 ·
            {{ slotDays }}일
          </p>
          <label class="schedule-field agent-start">
            시작일
            <input
              v-model="answers.startDate"
              type="date"
              name="startDate"
              :min="today"
              :max="shiftDate(today, 30)"
            />
          </label>
          <button
            class="side-text-button"
            type="button"
            :disabled="!slots.size"
            @click="slots = new Set()"
          >
            모두 지우기
          </button>
        </div>
      </div>

      <div v-else class="agent-result">
        <div v-if="generating" class="agent-progress" role="status" aria-live="polite">
          <ol>
            <li
              v-for="(label, index) in progressLabels"
              :key="label"
              :class="{ current: index === progress, passed: index < progress }"
            >
              {{ label }}
            </li>
          </ol>
          <p>
            에이전트가 {{ answers.target.trim() }} 커리큘럼을 짜고 있어요. 조금만 기다려 주세요.
          </p>
        </div>
        <template v-else-if="result">
          <p class="agent-summary">
            <strong>{{
              [answers.target.trim(), stageLabel, studyMode].filter(Boolean).join(' ')
            }}</strong>
            · {{ field?.label }}
          </p>
          <p v-for="note in resultNotes" :key="note" class="agent-note" role="status">
            {{ note }}
          </p>
          <p v-if="result.weekGoal" class="agent-goal">
            <span class="agent-tag">이번 주 목표</span> {{ result.weekGoal }}
          </p>
          <p v-if="insightText" class="agent-insight">{{ insightText }}</p>
          <CurriculumPreview v-if="!savedCount" ref="preview" :draft="draft" />
          <details v-if="materials.length" class="agent-sources" :open="!roadmap">
            <summary>{{ roadmap ? '공식 자료와 참고한 글' : '추천 학습자료' }}</summary>
            <ul class="agent-materials">
              <li v-for="item in materials" :key="item.title">
                <span class="agent-tag">{{ item.kind }}</span>
                <a v-if="item.url" :href="item.url" target="_blank" rel="noopener noreferrer">{{
                  item.title
                }}</a>
                <span v-else>{{ item.title }}</span>
              </li>
            </ul>
          </details>
        </template>
        <p v-if="notice && !result" class="hint" role="status">{{ notice }}</p>
      </div>
    </section>

    <p v-if="step === 1 && missingAnswer" class="agent-target-note" role="status">
      {{ missingAnswer }}
    </p>
    <p v-if="step === 2 && registering" class="agent-target-note" role="status">
      시험을 등록하는 동안 시간표를 선택할 수 있어요.
    </p>
    <div v-if="step === 2 && notice" class="agent-note" role="alert">
      {{ notice }}
      <button class="side-text-button" type="button" @click="registerExam">
        시험 등록 다시 시도
      </button>
    </div>
    <div
      v-if="confirming"
      class="schedule-actions agent-actions agent-confirm"
      role="group"
      aria-label="확인"
    >
      <template v-if="confirming === 'save'">
        <p role="status">계획 {{ draft.plans.length }}개를 수련 일정에 담을까요?</p>
        <button class="quiet-button" type="button" :disabled="draft.busy" @click="confirming = ''">
          더 고치기
        </button>
        <button
          class="primary"
          type="button"
          data-agent-save
          :disabled="draft.busy"
          @click="complete"
        >
          {{ draft.busy ? '담는 중…' : '담기' }}
        </button>
      </template>
      <template v-else>
        <p role="alert">이전 단계로 가면 수정한 내용이 사라져요.</p>
        <button class="quiet-button" type="button" @click="confirming = ''">계속 고치기</button>
        <button class="primary" type="button" @click="goBack">이전 단계로</button>
      </template>
    </div>
    <div v-else class="schedule-actions agent-actions" :class="{ 'agent-complete': step === 3 }">
      <p v-if="step === 3 && result && notice" class="agent-complete-note" role="status">
        {{ notice }}
      </p>
      <button
        v-if="step === 0"
        class="quiet-button"
        type="button"
        @click="yard.openPanel('schedule')"
      >
        수련 일정으로
      </button>
      <button
        v-else
        class="quiet-button"
        type="button"
        :disabled="draft.busy || savingProgress"
        @click="goBack"
      >
        이전 두루마리
      </button>
      <button
        v-if="step < 3"
        class="primary"
        type="button"
        data-agent-next
        :disabled="!canNext"
        @click="nextStep"
      >
        {{ step === 2 ? '커리큘럼 짜기' : '다음 두루마리' }}
      </button>
      <button
        v-else-if="savedCount"
        class="primary"
        type="button"
        @click="yard.openPanel('schedule')"
      >
        수련 일정에서 보기
      </button>
      <button
        v-else
        class="primary"
        type="button"
        data-agent-complete
        :disabled="generating || draft.busy || !draft.plans.length"
        @click="askSave"
      >
        완료
      </button>
    </div>
  </div>
</template>

<style scoped>
.agent-result {
  display: grid;
  gap: 8px;
  min-width: 0;
}
.agent-sources {
  min-width: 0;
  margin: 0;
}
.agent-sources summary {
  padding-block: 4px;
  cursor: pointer;
}
.agent-sources a {
  overflow-wrap: anywhere;
}
.agent-complete,
.agent-confirm {
  position: sticky;
  bottom: calc(-24px - var(--safe-bottom));
  z-index: 2;
  padding-block: 8px calc(12px + var(--safe-bottom));
  border-top: 1px solid var(--line);
  background: #f4e8d2;
}
.agent-complete .agent-complete-note {
  flex: 1 0 100%;
  margin: 0;
  color: #872f25;
}
.agent-confirm p {
  flex: 1 1 200px;
  margin: 0;
}
</style>
