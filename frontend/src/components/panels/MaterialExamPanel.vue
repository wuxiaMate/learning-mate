<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { getStudyMaterial, studyPdf } from '@/api/studyAgent'
import { usePdfDownload } from '@/composables/usePdfDownload'
import { useStudyUnits } from '@/composables/useStudyUnits'
import { PANEL_PROPS } from '@/lib/panel'
import { courseLabel, examStage, studyFileName, studyPercent } from '@/lib/studyMaterial'
import { useYardStore } from '@/stores/yard'
import StudyExtras from './StudyExtras.vue'

/** 시험의 지금 공부할 과정(단원) 하나. 목차에서 고른 단원(itemKey)이 있으면 그 단원부터 보여 준다. */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, required: true } })

const PARTS = [
  { part: 'material', title: '학습 자료', button: '학습 자료 다운받기' },
  { part: 'questions', title: '기출 유형 문제 20개', button: '기출 문제 다운받기' },
]

const yard = useYardStore()
const stage = examStage(props.exam.name)
const { state, subjects, checking, checkError, check, load } = useStudyUnits(stage)
const unitKey = ref(props.itemKey)
const heading = ref(null)
const topics = ref([])
const { saving, notice, download } = usePdfDownload()
let controller = null

/** 자료가 있는 단원만 과목 순서대로 */
const units = computed(() =>
  subjects.value.flatMap((subject) =>
    subject.units.filter(({ steps }) => steps).map((unit) => ({ ...unit, subject: subject.name })),
  ),
)
const percent = computed(() => studyPercent(subjects.value))
const position = computed(() => units.value.findIndex((unit) => unit.unitKey === unitKey.value))
const unit = computed(() => units.value[position.value])
const previous = computed(() => units.value[position.value - 1])
const next = computed(() => units.value[position.value + 1])
const parts = computed(() => PARTS.filter(({ part }) => unit.value?.parts[part] !== undefined))

/** 1. 단원에서 배우는 내용의 제목, 불러오지 못하면 목록만 숨김 */
async function loadTopics() {
  controller?.abort()
  controller = new AbortController()
  const { signal } = controller
  topics.value = []
  try {
    const material = await getStudyMaterial(stage, unitKey.value, signal)
    if (!signal.aborted) topics.value = material?.steps.map(({ title }) => title) ?? []
  } catch {
    // 제목을 몰라도 자료는 내려받을 수 있다.
  }
}
// 단원을 불러오면 아직 끝내지 않은 첫 단원을, 모두 끝냈으면 마지막 단원을 연다.
watch(units, (list) => {
  if (list.length && !unit.value) {
    unitKey.value = (list.find((item) => item.state !== 'done') ?? list.at(-1)).unitKey
  }
})
watch(
  () => unit.value?.unitKey,
  (key) => key && loadTopics(),
)
onBeforeUnmount(() => controller?.abort())

/** 1. 열린 단원으로 옮기고 제목부터 다시 보이기 */
async function go(target) {
  unitKey.value = target.unitKey
  notice.value = ''
  checkError.value = ''
  await nextTick()
  heading.value?.closest('.panel-content')?.scrollTo(0, 0)
  heading.value?.focus({ preventScroll: true })
}
</script>

<template>
  <div class="agent-layout side-data">
    <p v-if="state === 'loading'" role="status">학습 과정을 불러오고 있어요.</p>
    <p v-else-if="state === 'failed'" role="alert">
      학습 과정을 불러오지 못했어요.
      <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
    </p>
    <template v-else>
      <header class="course-progress">
        <div>
          <progress
            v-if="percent !== null"
            :value="percent"
            max="100"
            aria-hidden="true"
          ></progress>
          <small role="status">{{
            percent === null ? exam.name : `전체 진행도 ${percent}%`
          }}</small>
        </div>
        <button
          class="quiet-button"
          type="button"
          data-open="material-index"
          @click="yard.openPanel('material-index', { exam })"
        >
          목차
        </button>
      </header>

      <p v-if="!unit" class="journal-empty">
        이 시험의 학습 자료는 아직 준비하고 있어요. 목차에서 시험 범위를 볼 수 있어요.
      </p>
      <template v-else>
        <section class="agent-scroll">
          <p class="agent-scroll-label">{{ courseLabel(position) }} 과정 · {{ unit.subject }}</p>
          <h3 ref="heading" tabindex="-1">{{ unit.name }}</h3>
          <template v-if="topics.length">
            <h4>이 과정에서 배우는 내용</h4>
            <ol class="unit-topics">
              <li v-for="topic in topics" :key="topic">{{ topic }}</li>
            </ol>
          </template>
          <ul class="unit-parts">
            <li v-for="{ part, title, button } in parts" :key="part">
              <button
                class="primary"
                type="button"
                :data-download="part"
                :disabled="Boolean(saving)"
                @click="
                  download(studyPdf[part](unit.unitKey), { stage }, studyFileName(exam, unit, part))
                "
              >
                {{ saving === studyPdf[part](unit.unitKey) ? 'PDF를 준비하고 있어요…' : button }}
              </button>
              <label>
                <input
                  type="checkbox"
                  :name="`done-${part}`"
                  :checked="unit.parts[part]"
                  :disabled="checking"
                  :aria-label="`${title} 완료`"
                  @change="check(unit, part, $event.target.checked)"
                />
                완료
              </label>
            </li>
          </ul>
          <p v-if="unit.questions" class="agent-target-note">
            기출 문제는 실제 기출의 유형을 따라 새로 만든 20문제예요.
          </p>
          <p v-if="notice || checkError" class="agent-note" role="alert">
            {{ notice || checkError }}
          </p>
        </section>

        <StudyExtras
          :key="unit.unitKey"
          :stage="stage"
          :unit-key="unit.unitKey"
          :topics="topics"
          :questions="unit.questions"
        />

        <nav class="schedule-actions agent-actions" aria-label="학습 과정 이동">
          <button class="quiet-button" type="button" :disabled="!previous" @click="go(previous)">
            이전 단계
          </button>
          <button
            class="primary"
            type="button"
            :disabled="!next || next.state === 'locked'"
            @click="go(next)"
          >
            다음 단계
          </button>
        </nav>
        <p v-if="next?.state === 'locked'" class="agent-target-note">
          {{ parts.length > 1 ? '학습 자료와 기출 문제를 모두' : '학습 자료를' }} 완료로 표시하면
          다음 단계가 열려요.
        </p>
      </template>
    </template>
  </div>
</template>

<style scoped>
.course-progress {
  display: flex;
  align-items: center;
  gap: 14px;
}
.course-progress div {
  display: grid;
  flex: 1;
  gap: 4px;
}
.course-progress small {
  color: var(--soft);
  font-size: 13px;
}
.course-progress .quiet-button {
  flex: none;
  width: auto;
  min-width: 72px;
}
progress {
  display: block;
  width: 100%;
  height: 9px;
  overflow: hidden;
  border: 0;
  border-radius: 5px;
  background: #dcc9a8;
  appearance: none;
}
progress::-webkit-progress-bar {
  background: #dcc9a8;
}
progress::-webkit-progress-value {
  background: #9e3c32;
}
progress::-moz-progress-bar {
  background: #9e3c32;
}
.agent-scroll h3:focus {
  outline: none;
}
h4 {
  margin: 0 0 6px;
  font-size: 15px;
}
.unit-topics {
  display: grid;
  gap: 3px;
  margin: 0 0 14px;
  padding-left: 24px;
  font-size: 14px;
}
.unit-parts {
  display: grid;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.unit-parts li {
  display: flex;
  align-items: center;
  gap: 12px;
}
.unit-parts button {
  flex: 1;
  min-height: 44px;
}
.unit-parts label {
  display: flex;
  flex: none;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  cursor: pointer;
}
.unit-parts input {
  width: 22px;
  height: 22px;
  margin: 0;
  accent-color: #2f7d4a;
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
