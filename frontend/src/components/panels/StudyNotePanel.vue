<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getExamSchedules, getStudyNote } from '@/api/studyAgent'
import { dayFormatter, daysBetween, localDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { STUDY_CODE, examStage } from '@/lib/studyMaterial'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 시험 하나의 비법 노트: 시험 정보, 합격 후기로 정리한 공부법, 추천 책과 강의 */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, required: true } })

const yard = useYardStore()
const stage = examStage(props.exam.name)
const days = daysBetween(useJournalStore().focusToday(), props.exam.examDate)
const dday = days > 0 ? `D-${days}` : days ? props.exam.examDate : 'D-Day'
const state = ref('loading')
const note = ref(null)
const schedule = ref(null)
let controller = null

const content = computed(() => note.value.content)
const facts = computed(() => {
  const { format, passRule, subjects } = note.value
  const { registerStart, registerEnd, start, end, passDate } = schedule.value ?? {}
  return [
    ['시험일', start ? period(start, end) : day(props.exam.examDate)],
    ['원서 접수', registerStart && period(registerStart, registerEnd)],
    ['발표', passDate && day(passDate)],
    ['시험 방식', format],
    ['합격 기준', passRule],
    [stage === 1 ? '과목' : '출제 영역', subjects.join(', ')],
  ].filter(([, value]) => value)
})
const links = computed(() =>
  [
    ['추천하는 책', content.value.books],
    ['추천하는 유튜브 강의', content.value.lectures],
    ['문제를 풀 수 있는 곳', content.value.sites],
  ].filter(([, items]) => items.length),
)

function day(value) {
  return dayFormatter.format(localDate(value))
}

function period(from, to) {
  return from === to ? day(from) : `${day(from)} ~ ${day(to)}`
}

/** 1. 노트를 불러오고, 회차 일정은 불러오지 못하면 시험일만 표시 */
async function load() {
  controller = new AbortController()
  const { signal } = controller
  state.value = 'loading'
  try {
    const [found, exams] = await Promise.all([
      getStudyNote(stage, signal),
      getExamSchedules(STUDY_CODE, signal).catch(() => ({ periods: [] })),
    ])
    if (signal.aborted) return
    note.value = found
    schedule.value = exams.periods.find(
      (item) =>
        item.stage === stage &&
        item.start <= props.exam.examDate &&
        item.end >= props.exam.examDate,
    )
    state.value = 'ready'
  } catch {
    if (!signal.aborted) state.value = 'failed'
  }
}

onMounted(load)
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div class="agent-layout side-data">
    <article class="agent-scroll study-note">
      <header>
        <h3>{{ exam.name }}</h3>
        <span>{{ dday }}</span>
      </header>
      <p v-if="state === 'loading'" role="status">비법 노트를 펼치고 있어요.</p>
      <p v-else-if="state === 'failed'" role="alert">
        비법 노트를 불러오지 못했어요.
        <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
      </p>
      <template v-else>
        <p class="note-summary">{{ content.summary }}</p>

        <h4>시험 정보</h4>
        <dl>
          <template v-for="[label, value] in facts" :key="label">
            <dt>{{ label }}</dt>
            <dd>{{ value }}</dd>
          </template>
        </dl>

        <h4>합격자들의 비법</h4>
        <ul>
          <li v-for="item in content.secrets" :key="item.title">
            <strong>{{ item.title }}</strong>
            <small>후기 {{ content.reviews }}개 중 {{ item.count }}개</small>
            <p>{{ item.text }}</p>
          </li>
        </ul>

        <h4>이 순서로 공부해요</h4>
        <ol>
          <li v-for="item in content.steps" :key="item.title">
            <strong>{{ item.title }}</strong>
            <p>{{ item.text }}</p>
          </li>
        </ol>

        <h4>조심할 점</h4>
        <ul>
          <li v-for="item in content.cautions" :key="item.title">
            <strong>{{ item.title }}</strong>
            <p>{{ item.text }}</p>
          </li>
        </ul>

        <template v-for="[label, items] in links" :key="label">
          <h4>{{ label }}</h4>
          <ul>
            <li v-for="item in items" :key="item.url">
              <a :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.title }}</a>
              <p>{{ item.note }}</p>
            </li>
          </ul>
        </template>

        <details>
          <summary>참고한 합격 후기 {{ content.sources.length }}개</summary>
          <ul>
            <li v-for="item in content.sources" :key="item.url">
              <a :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.title }}</a>
            </li>
          </ul>
          <p>{{ content.checkedAt }}에 확인한 내용이에요. 후기는 개인 경험이라 다를 수 있어요.</p>
        </details>
      </template>
    </article>
    <button
      class="primary"
      type="button"
      data-open="material-exam"
      @click="yard.openPanel('material-exam', { exam })"
    >
      학습 자료 보러 가기
    </button>
  </div>
</template>

<style scoped>
.study-note header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.study-note header span {
  flex: none;
  color: var(--cinnabar);
  font-weight: 700;
}
.note-summary {
  margin: 0;
  padding: 12px 16px;
  border-left: 4px solid #9e3c32;
  background: #fff1e2;
  font: 700 18px/1.5 var(--serif);
}
.study-note h4 {
  margin: 20px 0 8px;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--line);
  color: var(--cinnabar);
  font: 700 18px/1.3 var(--serif);
}
.study-note dl {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  gap: 6px 10px;
  margin: 0;
}
.study-note dt,
.study-note small,
.study-note details p {
  color: var(--soft);
  font-size: 13px;
}
.study-note dd {
  margin: 0;
}
.study-note :is(ul, ol) {
  display: grid;
  gap: 10px;
  margin: 0;
  padding-left: 22px;
}
.study-note li small {
  margin-left: 8px;
}
.study-note li p {
  margin: 2px 0 0;
}
.study-note a {
  color: #9e3c32;
  font-weight: 700;
}
.study-note details {
  margin-top: 20px;
  border-top: 1px solid var(--line);
}
.study-note summary {
  min-height: 44px;
  padding: 10px 0;
  cursor: pointer;
}
</style>
