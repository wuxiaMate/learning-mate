<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { getStudyExtra, getStudyMaterial, saveStudyCompletion } from '@/api/studyAgent'
import StudyMaterialBlock from '@/components/panels/StudyMaterialBlock.vue'
import { FREQUENCY, loadProgress, saveProgress, stepMinutes } from '@/lib/studyMaterial'
import { useAuthStore } from '@/stores/auth'

/** 단원의 학습 자료(stage, unitKey) 또는 내 추가 학습자료(extraId)를 단계별로 읽는 페이지. 새 탭으로 연다. */
const props = defineProps({
  stage: { type: String, default: '' },
  unitKey: { type: String, default: '' },
  extraId: { type: String, default: '' },
})

const auth = useAuthStore()
const heading = ref(null)
const list = ref(null)
const state = ref('loading')
const material = ref(null)
const progress = ref({ done: [], missed: [] })
const current = ref(0)
const finished = ref(false)
const saveFailed = ref(false)

const name = computed(() => material.value?.unitName ?? material.value?.title)
const steps = computed(() => material.value?.steps ?? [])
const done = computed(() => new Set(progress.value.done))
const missed = computed(() => [...progress.value.missed].sort((left, right) => left - right))
const firstOpen = () => steps.value.findIndex((_, index) => !done.value.has(index))
const step = computed(() => steps.value[current.value])
const last = computed(() => current.value === steps.value.length - 1)
const pageTitle = document.title
// 이 기기에 진도를 남길 이름
const progressId = props.extraId ? ['extra', props.extraId] : [props.stage, props.unitKey]

/**
 * 자료 불러오기
 * 1. 아직 만들지 않은 단원은 준비 중으로 표시, 실패하면 다시 시도할 수 있게 표시
 * 2. 이 기기에 남긴 진도에서 아직 읽지 않은 첫 단계 열기
 */
async function load() {
  state.value = 'loading'
  try {
    material.value = await (props.extraId
      ? getStudyExtra(props.extraId)
      : getStudyMaterial(props.stage, props.unitKey))
  } catch {
    state.value = 'failed'
    return
  }
  state.value = material.value ? 'ready' : 'empty'
  if (!material.value) return
  document.title = name.value + ' 학습 자료'
  progress.value = loadProgress(auth.user?.id, ...progressId, steps.value.length)
  current.value = Math.max(0, firstOpen())
}
onMounted(load)
onBeforeUnmount(() => (document.title = pageTitle))

/** 1. 단계를 열고 맨 위에서 시작, 화면 낭독기가 새 제목을 읽도록 초점 이동 */
async function show(index) {
  finished.value = index < 0
  if (index >= 0) current.value = index
  if (list.value) list.value.open = false
  await nextTick()
  window.scrollTo(0, 0)
  heading.value.focus({ preventScroll: true })
}

function update(change) {
  progress.value = { ...progress.value, ...change }
  saveProgress(auth.user?.id, ...progressId, progress.value)
}

/**
 * 이해했어요
 * 1. 지금 단계를 읽은 것으로 표시
 * 2. 단원 자료를 모두 읽었으면 학습 자료 화면에도 학습 자료 완료로 표시
 * 3. 다음 단계로, 마지막이면 아직 읽지 않은 첫 단계로, 모두 읽었으면 마침 화면으로 이동
 */
function complete() {
  update({ done: [...new Set([...progress.value.done, current.value])] })
  if (firstOpen() < 0 && !props.extraId) void saveCompletion()
  void show(last.value ? firstOpen() : current.value + 1)
}

async function saveCompletion() {
  saveFailed.value = false
  try {
    await saveStudyCompletion(Number(props.stage), props.unitKey, 'material', true)
  } catch {
    saveFailed.value = true
  }
}

function miss() {
  update({ missed: [...new Set([...progress.value.missed, current.value])] })
}

/** 1. 틀린 단계 다시 보기: 목록에서 빼고 그 단계 열기 (또 틀리면 다시 들어감) */
function review(index) {
  update({ missed: progress.value.missed.filter((item) => item !== index) })
  void show(index)
}

function restart() {
  update({ done: [], missed: [] })
  void show(0)
}
</script>

<template>
  <main class="panel study-material">
    <header class="material-head">
      <h1>{{ name ?? '학습 자료' }}</h1>
      <progress
        v-if="steps.length"
        class="material-progress"
        :max="steps.length"
        :value="done.size"
        :aria-label="`${steps.length}단계 중 ${done.size}단계 완료`"
      ></progress>
    </header>

    <div v-if="state !== 'ready'" class="material-body">
      <p v-if="state === 'loading'" role="status">학습 자료를 불러오고 있어요.</p>
      <p v-else-if="state === 'empty'">이 단원의 학습 자료는 아직 준비 중이에요.</p>
      <p v-else role="alert">
        학습 자료를 불러오지 못했어요.
        <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
      </p>
    </div>
    <div v-else class="material-body">
      <p v-if="extraId" class="material-meta">내가 적은 내용: {{ material.question }}</p>
      <details ref="list" class="material-steps">
        <summary>학습 단계 {{ done.size }}/{{ steps.length }} 완료</summary>
        <ol>
          <li v-for="(item, index) in steps" :key="index">
            <button
              type="button"
              :aria-current="!finished && index === current ? 'step' : null"
              @click="show(index)"
            >
              <span aria-hidden="true">{{ done.has(index) ? '✓' : index + 1 }}</span>
              {{ item.title }}
              <small>{{ done.has(index) ? '완료 · ' : '' }}{{ stepMinutes(item) }}분</small>
            </button>
          </li>
        </ol>
      </details>

      <template v-if="finished">
        <h2 ref="heading" tabindex="-1">{{ name }} 학습을 모두 마쳤어요</h2>
        <p>
          {{
            missed.length
              ? '문제를 틀린 단계예요. 다시 보고 풀어 보세요.'
              : '틀린 문제 없이 마쳤어요. 며칠 뒤 떠올려 보기를 다시 해 보세요.'
          }}
        </p>
        <p v-if="saveFailed" role="alert">
          완료 표시를 저장하지 못했어요.
          <button class="side-text-button" type="button" @click="saveCompletion">다시 저장</button>
        </p>
        <button
          v-for="index in missed"
          :key="index"
          type="button"
          class="quiet-button"
          @click="review(index)"
        >
          {{ steps[index].title }} 다시 보기
        </button>
      </template>
      <template v-else>
        <div>
          <h2 ref="heading" tabindex="-1">{{ step.title }}</h2>
          <p class="material-meta">
            {{ current + 1 }}단계 · 약 {{ stepMinutes(step) }}분<template
              v-if="FREQUENCY[step.frequency]"
            >
              · {{ FREQUENCY[step.frequency] }}</template
            >
          </p>
        </div>
        <StudyMaterialBlock
          v-for="(block, index) in step.blocks"
          :key="`${current}-${index}`"
          :block="block"
          @missed="miss"
        />
        <p class="material-meta">
          AI가 작성한 학습 자료예요.{{
            extraId
              ? ' 틀린 내용이 있을 수 있으니 중요한 내용은 단원 자료와 함께 확인해 주세요.'
              : ''
          }}
          시간은 분량으로 계산한 예상값이에요.
        </p>
      </template>
    </div>

    <footer v-if="state === 'ready'" class="material-foot">
      <template v-if="finished">
        <button type="button" class="quiet-button" @click="restart">처음부터 다시 보기</button>
      </template>
      <template v-else>
        <button v-if="current" type="button" class="quiet-button" @click="show(current - 1)">
          이전 단계
        </button>
        <button type="button" class="primary" data-material-next @click="complete">
          {{ last ? (extraId ? '이 자료 마치기' : '이 단원 마치기') : '이해했어요, 다음 단계' }}
        </button>
      </template>
    </footer>
  </main>
</template>

<style scoped>
/* 새 탭에서 문서처럼 읽도록 휴대폰 폭으로 묶은 앱 틀을 넓힌다. */
:global(.app-frame:has(.study-material)) {
  --app-width: min(100%, 820px);
}
.study-material {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  color: var(--paper);
  background: #fff5e7;
}
.material-head {
  position: sticky;
  z-index: 1;
  top: 0;
  color: #fff5dc;
  background: #1c343c;
}
.material-head h1 {
  margin: 0;
  padding: calc(12px + var(--safe-top)) 18px 12px;
  font-size: 20px;
  line-height: 1.3;
}
.material-progress {
  display: block;
  width: 100%;
  height: 4px;
  border: 0;
  background: #e2cfae;
  appearance: none;
}
.material-progress::-webkit-progress-bar {
  background: #e2cfae;
}
.material-progress::-webkit-progress-value {
  background: #9e3c32;
}
.material-progress::-moz-progress-bar {
  background: #9e3c32;
}
/* 긴 글이라 장식 글꼴 대신 읽기 쉬운 글꼴을 쓴다. */
.material-body {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr);
  align-content: start;
  gap: 14px;
  padding: 16px 18px 28px;
  overflow-wrap: anywhere;
  word-break: keep-all;
  font:
    15px/1.75 'Malgun Gothic',
    'Apple SD Gothic Neo',
    sans-serif;
}
.material-body h2 {
  margin: 0;
  font-size: 22px;
  line-height: 1.4;
}
.material-body h2:focus {
  outline: none;
}
.material-body p {
  margin: 0;
}
.material-meta {
  color: var(--soft);
  font-size: 13px;
}
.material-steps {
  border: 1px solid #d9c5a6;
  border-radius: 8px;
  background: #fffaf1;
}
.material-steps summary {
  padding: 8px 14px;
  font-size: 14px;
  cursor: pointer;
}
.material-steps ol {
  margin: 0;
  padding: 0 6px 6px;
  list-style: none;
}
.material-steps button {
  display: grid;
  grid-template-columns: 24px minmax(0, 1fr) auto;
  gap: 8px;
  align-items: center;
  width: 100%;
  min-height: 44px;
  padding: 4px 8px;
  border: 0;
  border-radius: 6px;
  color: inherit;
  background: none;
  font: inherit;
  text-align: left;
}
.material-steps button:hover {
  background: #f3e4bf;
}
.material-steps button[aria-current] {
  background: #e4eadb;
  font-weight: 700;
}
.material-steps button span {
  color: #9e3c32;
  text-align: center;
}
.material-foot {
  position: sticky;
  bottom: 0;
  display: flex;
  gap: 8px;
  padding: 10px 16px calc(10px + var(--safe-bottom));
  border-top: 1px solid var(--line);
  background: #fff5e7;
}
.material-foot button {
  min-height: 46px;
}
.material-foot .primary {
  flex: 1;
}
</style>
