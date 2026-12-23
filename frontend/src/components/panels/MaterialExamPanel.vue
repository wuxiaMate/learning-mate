<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getStudyMaterials, studyMaterialPdf } from '@/api/studyAgent'
import { dayFormatter, daysBetween, localDate } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { completeUnit, examStage, unitState } from '@/lib/studyMaterial'
import { loadOrder, orderWeeks, studyDays } from '@/lib/studyOrder'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/**
 * 시험 하나의 단원과 학습 자료
 * - 에이전트로 순서를 정한 시험은 주별로, 정하지 않았거나 지난 시험은 과목별로 보여 준다
 */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, required: true } })

const LABELS = { none: '자료 준비 중', ready: '시작 전', now: '공부 중', done: '완료' }

const auth = useAuthStore()
const yard = useYardStore()
const today = useJournalStore().focusToday()
const owner = auth.user?.id
const stage = examStage(props.exam.name)
const days = daysBetween(today, props.exam.examDate)
const dday = days > 0 ? `D-${days}` : days ? props.exam.examDate : 'D-Day'
const order = days >= 0 ? loadOrder(owner, props.exam.id) : null
const review = order && studyDays(order.start, props.exam.examDate).review
const state = ref('loading')
const subjects = ref([])
// 완료를 누르거나 다른 탭에서 진도가 바뀌면 이 기기에 남긴 진도를 다시 읽는다.
const revision = ref(0)
let controller = null

const list = computed(() => {
  void revision.value
  return subjects.value.map((subject) => ({
    ...subject,
    units: subject.units.map((unit, index) => ({
      ...unit,
      number: index + 1,
      subject: subject.name,
      state: unitState(owner, stage, unit),
    })),
  }))
})
const units = computed(() => list.value.flatMap((subject) => subject.units))
const doneCount = computed(() => units.value.filter((unit) => unit.state === 'done').length)

/** 1. 순서를 정했으면 이번 주부터 주별로 묶고, 그 안에 없는 완료한 단원은 맨 아래에 모음 */
const groups = computed(() => {
  if (!order) {
    return list.value.map(({ code, name, units }) => ({ key: code, title: name, items: units }))
  }
  const byKey = new Map(units.value.map((unit) => [unit.unitKey, unit]))
  const planned = order.unitKeys.filter((key) => byKey.has(key))
  // 순서를 정할 때 이미 완료해 뺐다가 완료를 취소한 단원은 맨 뒤에 붙인다.
  const added = units.value.filter(
    ({ unitKey, state }) => state !== 'done' && !planned.includes(unitKey),
  )
  const weeks = orderWeeks([...planned.map((key) => byKey.get(key)), ...added], {
    start: order.start,
    examDate: props.exam.examDate,
    today,
  }).map((week, index) => ({
    key: week.from,
    title: (index ? '' : '이번 주 · ') + period(week),
    items: week.items,
  }))
  const shown = new Set(weeks.flatMap(({ items }) => items.map(({ unitKey }) => unitKey)))
  const finished = units.value
    .filter(({ unitKey, state }) => state === 'done' && !shown.has(unitKey))
    .map((unit, index) => ({ ...unit, number: index + 1 }))
  return finished.length
    ? [...weeks, { key: 'finished', title: '완료한 단원', items: finished }]
    : weeks
})

function period({ from, to }) {
  const [first, last] = [from, to].map((day) => dayFormatter.format(localDate(day)))
  return first === last ? first : `${first} ~ ${last}`
}

function toggle(unit) {
  completeUnit(owner, stage, unit.unitKey, unit.state !== 'done')
  refreshProgress()
}

function refreshProgress() {
  revision.value += 1
}

async function load() {
  controller = new AbortController()
  state.value = 'loading'
  try {
    subjects.value = await getStudyMaterials(stage, controller.signal)
    state.value = 'ready'
  } catch {
    if (!controller.signal.aborted) state.value = 'failed'
  }
}

onMounted(() => {
  window.addEventListener('storage', refreshProgress)
  void load()
})
onBeforeUnmount(() => {
  window.removeEventListener('storage', refreshProgress)
  controller?.abort()
})
</script>

<template>
  <div class="agent-layout side-data">
    <section class="agent-scroll">
      <header class="order-head">
        <h3>{{ exam.name }}</h3>
        <span>{{ dday }}</span>
      </header>
      <p v-if="order" class="agent-note">{{ order.reason }}</p>
      <p v-if="state === 'loading'" role="status">단원을 불러오고 있어요.</p>
      <p v-else-if="state === 'failed'" role="alert">
        단원을 불러오지 못했어요.
        <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
      </p>
      <template v-else>
        <p class="agent-target-note" role="status">
          {{ units.length }}단원 중 {{ doneCount }}단원 완료
        </p>
        <component
          :is="index ? 'details' : 'section'"
          v-for="(group, index) in groups"
          :key="group.key"
          class="order-week"
        >
          <component :is="index ? 'summary' : 'h4'">
            {{ group.title }}
            <small>{{ group.items.length }}단원</small>
          </component>
          <p v-if="!group.items.length" class="agent-target-note">
            이번 주에 새로 볼 단원이 없어요. 배운 단원을 복습해 보세요.
          </p>
          <ol v-else>
            <li v-for="unit in group.items" :key="unit.unitKey" :class="unit.state">
              <b aria-hidden="true">{{ unit.state === 'done' ? '✓' : unit.number }}</b>
              <span>
                <strong>{{ unit.name }}</strong>
                <small
                  >{{ unit.subject }} · {{ LABELS[unit.state]
                  }}{{ unit.late ? ' · 지난주에서 넘어왔어요' : '' }}</small
                >
              </span>
              <div class="unit-actions">
                <a
                  v-if="unit.pdf"
                  :href="studyMaterialPdf(stage, unit.unitKey)"
                  download
                  :aria-label="`${unit.name} 학습 자료 PDF 다운받기`"
                  >다운받기</a
                >
                <button
                  :class="unit.state === 'done' ? 'side-text-button' : 'quiet-button'"
                  type="button"
                  :aria-label="`${unit.name} ${unit.state === 'done' ? '완료 취소' : '학습 완료'}`"
                  @click="toggle(unit)"
                >
                  {{ unit.state === 'done' ? '완료 취소' : '학습 완료' }}
                </button>
              </div>
            </li>
          </ol>
        </component>
        <p v-if="review" class="agent-target-note">
          시험 전 마지막 한 주는 복습하도록 비워 뒀어요.
        </p>
      </template>
    </section>
    <button
      v-if="days > 0"
      :class="order ? 'quiet-button' : 'primary'"
      type="button"
      data-open="study-plan-edit"
      @click="yard.openPanel('study-plan-edit', { exam })"
    >
      {{ order ? '순서 다시 정하기' : '에이전트로 공부 순서 정하기' }}
    </button>
  </div>
</template>

<style scoped>
.order-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.order-head span {
  flex: none;
  color: var(--cinnabar);
  font-weight: 700;
}
.order-week {
  border-top: 1px solid var(--line);
}
.order-week :is(h4, summary) {
  margin: 0;
  padding: 10px 0;
  font-size: 16px;
  font-weight: 700;
}
.order-week summary {
  min-height: 44px;
  cursor: pointer;
}
.order-week small {
  color: var(--soft);
  font-size: 13px;
  font-weight: 400;
}
.order-week ol {
  display: grid;
  gap: 6px;
  margin: 0 0 12px;
  padding: 0;
  list-style: none;
}
.order-week li {
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  align-items: center;
  gap: 6px 10px;
  padding-bottom: 6px;
}
.order-week li > span {
  display: grid;
  min-width: 0;
  overflow-wrap: anywhere;
}
.order-week b {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 2px solid #c7a46b;
  border-radius: 50%;
  background: #fffaf0;
  font-size: 14px;
}
.order-week .none b {
  border-style: dashed;
  background: #f6e9d2;
}
.order-week .now b {
  border-color: #9e3c32;
  color: #9e3c32;
}
.order-week .done b {
  border-color: #2f7d4a;
  color: #fff;
  background: #2f7d4a;
}
.unit-actions {
  display: flex;
  grid-column: 2;
  gap: 8px;
}
.unit-actions :is(a, button) {
  display: grid;
  flex: 1 1 0;
  place-items: center;
  max-width: 160px;
  min-height: 44px;
  padding: 4px 12px;
  border-radius: 6px;
}
.unit-actions a {
  color: #fff7e9;
  background: #9e3c32;
  text-decoration: none;
}
.unit-actions a:hover {
  background: #873a2e;
}
</style>
