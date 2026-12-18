<script setup>
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { WEEKDAYS, dayFormatter, localDate, shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  AGENT_FIELDS,
  AGENT_HOURS,
  AGENT_JOBS,
  AGENT_TARGETS,
  agentMaterials,
  buildCurriculum,
  slotKey,
} from '@/lib/studyAgent'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()
const SCROLLS = ['첫째 두루마리', '둘째 두루마리', '셋째 두루마리', '마지막 두루마리']
const STEP_TITLES = [
  '무엇을 수련하나요?',
  '목표와 나에 대해 알려 주세요',
  '수련할 시간을 시간표에 칠해 주세요',
  '이번 주 수련 커리큘럼',
]
const step = ref(0)
const notice = ref('')
const answers = reactive({
  field: '',
  target: '',
  job: '',
  startDate: shiftDate(journal.focusToday(), 1),
})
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
const canNext = computed(() => {
  if (step.value === 0) return Boolean(answers.field)
  if (step.value === 1) return Boolean(answers.target.trim() && answers.job)
  return slots.value.size > 0
})
const slotDays = computed(() => new Set([...slots.value].map((key) => key.split('-')[0])).size)
const curriculum = computed(() =>
  step.value === 3
    ? buildCurriculum({ ...answers, target: answers.target.trim(), slots: slots.value })
    : [],
)
const materials = computed(() =>
  step.value === 3 ? agentMaterials(answers.field, answers.target.trim()) : [],
)

function chooseField(id) {
  if (answers.field !== id) answers.target = ''
  answers.field = id
}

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

function dayText(item) {
  return `${dayFormatter.format(localDate(item.date))} (${WEEKDAYS[item.weekday]})`
}

/**
 * 커리큘럼을 수련 일정 초안으로 담기
 * 1. 생성한 계획 수를 안내
 * 2. TODO(API 연결): 계획 일괄 등록 API 연결 후 실제 계획 생성
 */
function apply() {
  notice.value = `${curriculum.value.length}개 계획을 수련 일정 초안에 담았어요.`
}

function restart() {
  step.value = 0
  notice.value = ''
}
</script>

<template>
  <div class="agent-layout side-data">
    <ol class="agent-steps" aria-label="질문 순서">
      <li
        v-for="(label, position) in SCROLLS"
        :key="label"
        :class="{ current: position === step, passed: position < step }"
        :aria-current="position === step ? 'step' : null"
      >
        <span>{{ position + 1 }}</span
        >{{ label }}
      </li>
    </ol>

    <section class="agent-scroll" aria-labelledby="agent-step-title">
      <p class="agent-scroll-label">{{ SCROLLS[step] }}</p>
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

      <div v-else-if="step === 1" class="agent-form">
        <label class="schedule-field">
          {{ targetLabel }}
          <input
            v-model="answers.target"
            name="target"
            list="agent-targets"
            placeholder="직접 입력하거나 아래에서 고르기"
          />
          <datalist id="agent-targets">
            <option v-for="item in AGENT_TARGETS[answers.field]" :key="item" :value="item"></option>
          </datalist>
        </label>
        <div class="agent-chips" aria-label="추천 목표">
          <button
            v-for="item in AGENT_TARGETS[answers.field]"
            :key="item"
            type="button"
            class="agent-chip"
            :aria-pressed="String(answers.target === item)"
            @click="answers.target = item"
          >
            {{ item }}
          </button>
        </div>
        <fieldset class="agent-choice">
          <legend>직업 (본인 정보)</legend>
          <label v-for="item in AGENT_JOBS" :key="item">
            <input v-model="answers.job" type="radio" name="job" :value="item" />{{ item }}
          </label>
        </fieldset>
      </div>

      <div v-else-if="step === 2" class="agent-timetable">
        <p class="agent-timetable-note">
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
        <div class="agent-timetable-summary">
          <p role="status">
            <strong>{{ slots.size }}칸</strong> 선택 · 주 {{ slots.size }}시간 · {{ slotDays }}일
          </p>
          <label class="schedule-field agent-start">
            시작일
            <input v-model="answers.startDate" type="date" name="startDate" />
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
        <p class="agent-summary">
          <strong>{{ answers.target }}</strong> · {{ field?.label }} · {{ answers.job }} · 주
          {{ slots.size }}시간 · {{ curriculum.length }}회
        </p>
        <ol class="agent-curriculum">
          <li v-for="item in curriculum" :key="item.date + item.time">
            <time :datetime="item.date">{{ dayText(item) }}</time>
            <span class="agent-tag">{{ item.tag }}</span>
            <strong>{{ item.title }}</strong>
            <small>{{ item.time }}~{{ item.end }} · {{ item.minutes }}분</small>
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
        <p v-if="notice" class="hint" role="status">{{ notice }}</p>
      </div>
    </section>

    <div class="schedule-actions agent-actions">
      <button
        v-if="step === 0"
        class="quiet-button"
        type="button"
        @click="yard.openPanel('schedule')"
      >
        수련 일정으로
      </button>
      <button v-else-if="step < 3" class="quiet-button" type="button" @click="step -= 1">
        이전 두루마리
      </button>
      <button v-else class="quiet-button" type="button" @click="restart">다시 묻기</button>
      <button
        v-if="step < 3"
        class="primary"
        type="button"
        data-agent-next
        :disabled="!canNext"
        @click="step += 1"
      >
        {{ step === 2 ? '커리큘럼 짜기' : '다음 두루마리' }}
      </button>
      <button v-else class="primary" type="button" @click="apply">수련 일정에 담기</button>
    </div>
  </div>
</template>
