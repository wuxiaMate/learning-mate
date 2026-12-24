<script setup>
import { computed } from 'vue'
import lockedIcon from '@/assets/icons/locked.png'
import { useStudyUnits } from '@/composables/useStudyUnits'
import { daysBetween } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { examStage, studyCount } from '@/lib/studyMaterial'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

/** 시험의 목차. 과목별 단원을 모두 보여 주고, 열린 단원을 누르면 그 과정으로 돌아간다. */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, required: true } })

const LABELS = {
  none: '자료 준비 중',
  locked: '앞 단원을 완료하면 열려요',
  ready: '지금 공부할 단원',
  now: '공부 중',
  done: '완료',
}

const yard = useYardStore()
const stage = examStage(props.exam.name)
const days = daysBetween(useJournalStore().focusToday(), props.exam.examDate)
const dday = days > 0 ? `D-${days}` : days ? props.exam.examDate : 'D-Day'
const { state, subjects, load } = useStudyUnits(stage)

const count = computed(() => studyCount(subjects.value))
/** 지금 공부할 단원이 있는 과목, 모두 완료했으면 첫 과목 */
const current = computed(() => {
  const index = subjects.value.findIndex(({ units }) =>
    units.some((unit) => ['now', 'ready'].includes(unit.state)),
  )
  return Math.max(0, index)
})
</script>

<template>
  <div class="agent-layout side-data">
    <section class="agent-scroll">
      <header class="exam-head">
        <h3>{{ exam.name }}</h3>
        <span>{{ dday }}</span>
      </header>
      <p v-if="state === 'loading'" role="status">단원을 불러오고 있어요.</p>
      <p v-else-if="state === 'failed'" role="alert">
        단원을 불러오지 못했어요.
        <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
      </p>
      <template v-else>
        <p class="agent-target-note" role="status">
          {{
            count.total
              ? `학습 자료 ${count.total}단원 중 ${count.done}단원 완료`
              : '이 시험의 학습 자료는 아직 준비하고 있어요.'
          }}
        </p>
        <details
          v-for="(subject, index) in subjects"
          :key="subject.code"
          class="unit-group"
          :open="index === current"
        >
          <summary>
            {{ subject.name }}
            <small>{{ subject.units.length }}단원</small>
          </summary>
          <ol>
            <li v-for="unit in subject.units" :key="unit.unitKey" :class="unit.state">
              <button
                type="button"
                :data-unit="unit.unitKey"
                :disabled="['none', 'locked'].includes(unit.state)"
                @click="yard.openPanel('material-exam', { exam, key: unit.unitKey })"
              >
                <b aria-hidden="true">
                  <img v-if="unit.state === 'locked'" :src="lockedIcon" alt="" />
                  <template v-else>{{ unit.state === 'done' ? '✓' : unit.number }}</template>
                </b>
                <span>
                  <strong>{{ unit.name }}</strong>
                  <small>{{ LABELS[unit.state] }}</small>
                </span>
              </button>
            </li>
          </ol>
        </details>
      </template>
    </section>
    <button
      class="quiet-button"
      type="button"
      data-open="study-note"
      @click="yard.openPanel('study-note', { exam })"
    >
      비법 노트 보기
    </button>
  </div>
</template>

<style scoped>
.exam-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.exam-head span {
  flex: none;
  color: var(--cinnabar);
  font-weight: 700;
}
.unit-group {
  border-top: 1px solid var(--line);
}
.unit-group summary {
  min-height: 44px;
  padding: 10px 0;
  font-size: 16px;
  font-weight: 700;
  cursor: pointer;
}
.unit-group small {
  color: var(--soft);
  font-size: 13px;
  font-weight: 400;
}
.unit-group ol {
  display: grid;
  gap: 6px;
  margin: 0 0 12px;
  padding: 0;
  list-style: none;
}
.side-data .unit-group button {
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 48px;
  padding: 4px 8px;
  border: 0;
  border-radius: 6px;
  color: inherit;
  background: none;
  text-align: left;
}
.side-data .unit-group button:hover:enabled {
  background: #fff1e2;
}
.side-data .unit-group button:disabled {
  opacity: 1;
  cursor: default;
}
.unit-group button > span {
  display: grid;
  min-width: 0;
  overflow-wrap: anywhere;
}
.unit-group b {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 2px solid #c7a46b;
  border-radius: 50%;
  background: #fffaf0;
  font-size: 14px;
}
.unit-group .none b {
  border-style: dashed;
  background: #f6e9d2;
}
.unit-group .locked b {
  border-color: #cdb892;
  background: #efe0c4;
}
.unit-group .locked strong {
  color: var(--soft);
}
.unit-group b img {
  width: 20px;
  height: 20px;
}
.unit-group :is(.now, .ready) b {
  border-color: #9e3c32;
  color: #9e3c32;
}
.unit-group .done b {
  border-color: #2f7d4a;
  color: #fff;
  background: #2f7d4a;
}
</style>
