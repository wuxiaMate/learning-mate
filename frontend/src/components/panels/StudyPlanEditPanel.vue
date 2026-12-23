<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useInformationExam } from '@/composables/useInformationExam'
import { errorMessage } from '@/api/errors'
import { createStudyOrder, getStudyMaterials } from '@/api/studyAgent'
import { shiftDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { AGENT_REQUEST_MAX } from '@/lib/studyAgent'
import { examStage, unitState } from '@/lib/studyMaterial'
import { loadOrder, saveOrder } from '@/lib/studyOrder'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 시험과 시험일, 원하는 순서를 받아 계획을 만든다. exam이 있으면 그 시험의 순서를 다시 정한다. */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, default: null } })

const STAGES = [
  { seq: 1, label: '필기' },
  { seq: 2, label: '실기' },
]

const auth = useAuthStore()
const yard = useYardStore()
const today = useJournalStore().focusToday()
const stage = ref(0)
const request = ref('')
const making = ref(false)
const notice = ref('')
const { options, date, loading, unavailable, manual, saved, register } = useInformationExam(
  stage,
  today,
)
let controller = null

const missing = computed(() => {
  if (props.exam) return ''
  if (!stage.value) return '시험을 골라 주세요.'
  if (!date.value) return '시험일을 골라 주세요.'
  return date.value <= today ? '오늘 이후의 시험일을 골라 주세요.' : ''
})
const status = computed(() => {
  if (making.value) return '에이전트가 순서를 정하고 있어요…'
  if (missing.value) return missing.value
  return saved.value && loadOrder(auth.user?.id, saved.value.id)
    ? '이미 만든 계획이 새 순서로 바뀌어요.'
    : ''
})

function chooseDate(day, direct = false) {
  manual.value = direct
  date.value = day
}

/**
 * 계획 만들기
 * 1. 고른 시험일을 내 시험에 등록하고 순서와 단원 목록을 함께 요청
 * 2. 이미 다 읽은 단원은 빼고 이 기기에 저장한 뒤 자료실의 그 시험으로 이동
 * 3. 실패하면 입력한 내용을 그대로 두고 이유 안내
 */
async function submit() {
  if (missing.value || making.value) return
  controller = new AbortController()
  const { signal } = controller
  const owner = auth.user?.id
  const selected = props.exam ? examStage(props.exam.name) : stage.value
  notice.value = ''
  making.value = true
  try {
    const exam = props.exam ?? (await register(signal))
    const [made, subjects] = await Promise.all([
      createStudyOrder({ stage: selected, request: request.value.trim() }, signal),
      getStudyMaterials(selected, signal),
    ])
    const done = new Set(
      subjects
        .flatMap((subject) => subject.units)
        .filter((unit) => unitState(owner, selected, unit) === 'done')
        .map((unit) => unit.unitKey),
    )
    saveOrder(owner, exam.id, {
      start: today,
      reason: made.reason,
      unitKeys: made.unitKeys.filter((key) => !done.has(key)),
    })
    yard.openPanel('material-exam', { exam })
  } catch (cause) {
    if (signal.aborted) return
    notice.value = errorMessage(cause, '순서를 정하지 못했어요. 다시 시도해 주세요.')
    making.value = false
  }
}

onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div class="agent-layout side-data">
    <section class="agent-scroll" aria-labelledby="agent-form-title">
      <h3 id="agent-form-title">무엇부터 공부할까요?</h3>
      <form id="agent-form" class="agent-form" :inert="making" @submit.prevent="submit">
        <p v-if="exam" class="agent-note">{{ exam.name }} · {{ exam.examDate }}</p>
        <fieldset v-else class="agent-choice">
          <legend>정보처리기사</legend>
          <label v-for="item in STAGES" :key="item.seq">
            <input v-model="stage" type="radio" name="stage" :value="item.seq" />{{ item.label }}
          </label>
        </fieldset>
        <fieldset v-if="stage" class="agent-choice agent-exams">
          <legend>시험일</legend>
          <small v-if="loading" role="status">큐넷 일정을 확인하고 있어요.</small>
          <small v-else-if="unavailable"
            >큐넷 일정을 갱신하지 못했어요. 시험일을 직접 입력할 수 있어요.</small
          >
          <small v-else-if="!options.length"
            >조회된 다음 회차가 없어요. 시험일을 직접 입력할 수 있어요.</small
          >
          <label v-for="([day, label], index) in options" :key="day">
            <input
              type="radio"
              name="exam"
              :checked="!manual && date === day"
              @change="chooseDate(day)"
            />
            {{ day }}{{ label === '내 시험' ? ' · ' : '' }}{{ label }}
            <span v-if="index === 0" class="agent-tag">가장 가까운 시험</span>
          </label>
          <label>
            <input type="radio" name="exam" :checked="manual" @change="chooseDate('', true)" />직접
            입력
          </label>
          <input
            v-if="manual"
            v-model="date"
            type="date"
            aria-label="시험일"
            :min="shiftDate(today, 1)"
          />
          <small
            >고른 날짜는 내 시험에 등록돼요.
            <template v-if="stage === 1">필기는 기간 첫날을 기준으로 해요.</template>
            <a
              href="https://www.q-net.or.kr/cst003.do?artlSeq=5283125&amp;boardId=Q001&amp;gSite=Q&amp;id=cst00302"
              target="_blank"
              rel="noopener noreferrer"
              >큐넷 2027년 시행계획</a
            >
          </small>
        </fieldset>
        <label class="schedule-field agent-request">
          <span>원하는 공부 순서 <small>(선택)</small></span>
          <textarea
            v-model="request"
            name="request"
            rows="3"
            :maxlength="AGENT_REQUEST_MAX"
            placeholder="예: SQL이 약해서 먼저 하고, 보안은 마지막에 할래요."
          ></textarea>
          <small
            >{{ request.length }}/{{ AGENT_REQUEST_MAX }}자 · 비워 두면 기본 순서로 정해요. 민감한
            개인정보는 적지 마세요.</small
          >
        </label>
      </form>
    </section>
    <p v-if="notice" class="agent-note" role="alert">{{ notice }}</p>
    <div class="schedule-actions agent-actions">
      <p class="agent-target-note" role="status">{{ status }}</p>
      <button
        class="primary"
        type="submit"
        form="agent-form"
        :disabled="Boolean(missing) || making"
      >
        순서 정하기
      </button>
    </div>
  </div>
</template>

<style scoped>
.agent-actions {
  align-items: center;
}
.agent-actions .primary:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
