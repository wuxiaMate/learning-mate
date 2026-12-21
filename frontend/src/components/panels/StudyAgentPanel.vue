<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useInformationExam } from '@/composables/useInformationExam'
import StudyProgress from './StudyProgress.vue'
import { errorCode, errorMessage } from '@/api/errors'
import { savePlan } from '@/api/plans'
import { createStudyCurriculum, searchStudyTargets } from '@/api/studyAgent'
import { WEEKDAYS, dayFormatter, localDate, shiftDate, formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  AGENT_FIELDS,
  AGENT_HOURS,
  AGENT_JOBS,
  AGENT_PLAN_COLOR,
  AGENT_PROGRESS,
  AGENT_REQUEST_MAX,
  agentMaterials,
  buildCurriculum,
  slotKey,
} from '@/lib/studyAgent'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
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
  job: '',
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
  if (!answers.job) return '직업을 선택해 주세요.'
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
const result = ref(null)
const applying = ref(false)
const applied = ref(false)
let progressTimer = null
let generateController = null

const roadmap = computed(() => result.value?.roadmap)
const duration = (minutes) => formatDuration(minutes * 60000)
const curriculum = computed(() => result.value?.items ?? [])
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
  applied.value = false
  generating.value = true
  progress.value = 0
  window.clearInterval(progressTimer)
  progressTimer = window.setInterval(() => {
    progress.value = Math.min(progress.value + 1, AGENT_PROGRESS.length - 1)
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
        job: answers.job,
        request: answers.request.trim(),
        startDate: answers.startDate,
        slots: [...eligibleSlots.value],
      },
      controller.signal,
    )
    if (generateController === controller) result.value = found
  } catch (cause) {
    if (controller.signal.aborted) return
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
    result.value = {
      source: 'RULE',
      grounded: false,
      exam: savedExam.value && { ...savedExam.value, date: savedExam.value.examDate },
      items,
      materials: agentMaterials(answers.field, target),
      notice:
        errorCode(cause) === 'STUDY_AGENT_LIMIT'
          ? errorMessage(cause)
          : '에이전트에 연결하지 못해 기본 커리큘럼으로 짰어요.',
    }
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

function dayText(item) {
  return `${dayFormatter.format(localDate(item.date))} (${WEEKDAYS[item.weekday]})`
}

// ------------------------------------------------------------
// 4. 수련 일정에 담기
// ------------------------------------------------------------

/**
 * 담을 계획에 연결할 시험과 과목 찾기
 * 1. 서버가 단계 계산에 쓴 내 시험이 있으면 그 시험
 * 2. 시험 이름과 같은 이름의 과목이 있을 때만 과목 연결 (새 과목은 만들지 않음)
 */
function planLinks() {
  const examId = result.value?.exam?.id
  const name = answers.target.trim()
  const subject = subjects.items.find((item) => item.name === name)
  return { ...(examId ? { examId } : {}), ...(subject ? { subjectId: subject.id } : {}) }
}

/**
 * 커리큘럼을 수련 일정에 담기
 * 1. 항목마다 기존 계획 등록 API를 차례로 호출
 * 2. 다른 계획과 겹치면(409 PLAN_OVERLAP) 건너뛴 칸으로 모으고 계속 진행
 * 3. 그 밖의 오류면 중단하고 그때까지 담은 수와 오류 안내
 * 4. 수련 일정을 시작일이 있는 주로 맞추고 결과 안내
 */
async function apply() {
  if (applying.value || applied.value || !curriculum.value.length) return
  applying.value = true
  notice.value = ''
  const links = planLinks()
  let created = 0
  const skipped = []
  let failure = ''
  for (const [index, item] of curriculum.value.entries()) {
    try {
      await savePlan(null, {
        date: item.date,
        study: information.value
          ? {
              stage: answers.stage,
              mode: studyMode.value,
              unitKey: roadmap.value?.work[index]?.unit.key ?? 'general',
              detail: item.detail ?? '',
            }
          : undefined,
        details: {
          title: item.title,
          colorKey: AGENT_PLAN_COLOR,
          startTime: item.time,
          endTime: item.end,
          targetMinutes: item.minutes,
          ...links,
        },
      })
      created += 1
    } catch (cause) {
      if (errorCode(cause) === 'PLAN_OVERLAP') {
        skipped.push(item)
        continue
      }
      failure = errorMessage(cause, '계획을 담지 못했어요.')
      break
    }
  }
  applying.value = false
  applied.value = !failure
  yard.schedule.selectedDate = answers.startDate
  const skippedText = skipped.length
    ? ` ${skipped.length}개는 다른 계획과 겹쳐 건너뛰었어요 (${skipped.map(dayText).join(', ')}).`
    : ''
  notice.value = failure
    ? `${created}개를 담은 뒤 멈췄어요. ${failure}`
    : `${created}개 계획을 수련 일정에 담았어요.${skippedText}`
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
  applied.value = false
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
        <fieldset class="agent-choice">
          <legend>직업 (본인 정보)</legend>
          <label v-for="item in AGENT_JOBS" :key="item">
            <input v-model="answers.job" type="radio" name="job" :value="item" />{{ item }}
          </label>
        </fieldset>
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
              v-for="(label, index) in AGENT_PROGRESS"
              :key="label"
              :class="{ current: index === progress, passed: index < progress }"
            >
              {{ label }}
            </li>
          </ol>
          <p>에이전트가 {{ answers.target.trim() }} 커리큘럼을 짜고 있어요. 30초 정도 걸려요.</p>
        </div>
        <template v-else-if="result">
          <p class="agent-summary">
            <strong>{{
              [answers.target.trim(), stageLabel, studyMode].filter(Boolean).join(' ')
            }}</strong>
            · {{ field?.label }} · {{ answers.job }} · 주 {{ eligibleSlots.size }}시간 ·
            {{ curriculum.length }}회
          </p>
          <p v-for="note in resultNotes" :key="note" class="agent-note" role="status">
            {{ note }}
          </p>
          <p v-if="result.weekGoal" class="agent-goal">
            <span class="agent-tag">이번 주 목표</span> {{ result.weekGoal }}
          </p>
          <p v-if="insightText" class="agent-insight">{{ insightText }}</p>
          <section v-if="roadmap" class="agent-roadmap">
            <strong
              >{{ studyMode }} 1회독 · {{ roadmap.completed }}/{{ roadmap.total }}개 완료</strong
            >
            <progress
              :max="roadmap.total"
              :value="roadmap.completed"
              aria-label="학습 진도"
            ></progress>
            <p>
              예정 {{ roadmap.pending }}개 · 다시 학습 {{ roadmap.retry }}개 · 직접 수정한 계획
              {{ roadmap.edited }}건
            </p>
            <p>
              남은 예상 학습량 {{ duration(roadmap.remainingMinutes) }}
              <template v-if="roadmap.availableMinutes != null">
                · 시험 전 확보 가능 {{ duration(roadmap.availableMinutes) }}</template
              >
            </p>
            <p
              v-if="
                roadmap.availableMinutes != null &&
                roadmap.remainingMinutes > roadmap.availableMinutes
              "
            >
              같은 시간표로는
              {{ duration(roadmap.remainingMinutes - roadmap.availableMinutes) }} 부족해요.
            </p>
            <p v-if="roadmap.longestRequiredMinutes">
              남은 과제 중 가장 긴 과제에는 연속
              {{ Math.ceil(roadmap.longestRequiredMinutes / 60) }}시간이 필요해요. 이번 시간표에
              맞지 않는 과제는 다음으로 남겨 둡니다.
            </p>
            <p v-if="roadmap.lighter">
              최근 미완료나 목표 시간 단축이 반복돼 새 문제를 줄이고 복습을 늘렸어요.
            </p>
            <p v-if="roadmap.latestScore != null">최근 모의고사 {{ roadmap.latestScore }}점</p>
            <p v-if="roadmap.weakSubjects.length">
              우선 복습 · {{ roadmap.weakSubjects.join(', ') }}
            </p>
            <small
              >{{
                studyMode === '개념'
                  ? '출제기준 항목당 1시간'
                  : '과목별 1시간과 전 범위 모의고사 3시간'
              }}
              기준이에요. 확보 가능 시간은 이번 주 시간표가 반복된다고 가정해요.</small
            >
          </section>
          <ol class="agent-curriculum">
            <li v-for="(item, index) in curriculum" :key="item.date + item.time">
              <time :datetime="item.date">{{ dayText(item) }}</time>
              <span class="agent-tag">{{ item.tag }}</span>
              <strong>{{ item.title }}</strong>
              <small>{{ item.time }}~{{ item.end }} · {{ item.minutes }}분</small>
              <p v-if="roadmap?.work[index]" class="agent-detail">
                <template v-if="!item.title.includes(roadmap.work[index].unit.scope)">
                  {{ roadmap.work[index].unit.scope }} ·
                </template>
                {{ roadmap.work[index].reason }}
              </p>
              <p v-if="item.detail" class="agent-detail">{{ item.detail }}</p>
            </li>
          </ol>
          <h4>추천 학습자료</h4>
          <ul class="agent-materials">
            <li v-for="item in materials" :key="item.title">
              <span class="agent-tag">{{ item.kind }}</span>
              <a v-if="item.url" :href="item.url" target="_blank" rel="noopener noreferrer">{{
                item.title
              }}</a>
              <span v-else>{{ item.title }}</span>
            </li>
          </ul>
        </template>
        <p v-if="notice" class="hint" role="status">{{ notice }}</p>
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
    <div class="schedule-actions agent-actions">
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
        :disabled="applying || savingProgress"
        @click="previous"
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
      <button v-else-if="applied" class="primary" type="button" @click="yard.openPanel('schedule')">
        수련 일정에서 보기
      </button>
      <button
        v-else
        class="primary"
        type="button"
        :disabled="generating || applying || !curriculum.length"
        @click="apply"
      >
        {{ applying ? '담는 중…' : '수련 일정에 담기' }}
      </button>
    </div>
  </div>
</template>
