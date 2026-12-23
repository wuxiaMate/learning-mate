<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { createStudyExtra, createStudyQuestions, getStudyExtras, studyPdf } from '@/api/studyAgent'
import { usePdfDownload } from '@/composables/usePdfDownload'

/** 과정의 내 추가 학습 자료: AI가 쓰는 개념집, 문제은행에서 뽑는 문제지. 단원이 바뀌면 key로 새로 만들어 쓴다. */
const props = defineProps({
  stage: { type: Number, required: true },
  unitKey: { type: String, required: true },
  // 단원에서 배우는 내용의 제목
  topics: { type: Array, required: true },
  // 문제은행이 있는 단원인지
  questions: { type: Boolean, required: true },
})

const QUESTION_MAX = 200
const LEVELS = [
  { value: 'hard', label: '상' },
  { value: 'normal', label: '중' },
  { value: 'easy', label: '하' },
]
const POLL_MS = 3000
const extras = ref([])
const failed = ref(false)
const opened = ref(false)
const kind = ref('')
const level = ref('normal')
const topic = ref('')
const question = ref('')
const first = ref(null)
const sending = ref(false)
const { saving, notice, download } = usePdfDownload()
const controller = new AbortController()
let timer = null

const creating = computed(() => extras.value.some(({ status }) => status === 'CREATING'))

/** 1. 목록을 불러오고, 만드는 중인 자료가 있으면 끝날 때까지 3초마다 다시 확인 */
async function load() {
  window.clearTimeout(timer)
  try {
    extras.value = await getStudyExtras(props.stage, props.unitKey, controller.signal)
    failed.value = false
  } catch {
    if (controller.signal.aborted) return
    failed.value = true
  }
  if (creating.value) timer = window.setTimeout(load, POLL_MS)
}

async function open() {
  opened.value = true
  kind.value = props.questions ? '' : 'CONCEPT'
  notice.value = ''
  await nextTick()
  first.value?.focus()
}

/** 1. 만들기를 시작하면 입력 칸을 닫고 목록에 표시, 실패하면 고르고 적은 내용 유지 */
async function create() {
  if (sending.value) return
  sending.value = true
  notice.value = ''
  const unit = { stage: props.stage, unitKey: props.unitKey }
  try {
    if (kind.value === 'QUESTIONS') await createStudyQuestions({ ...unit, level: level.value })
    else {
      await createStudyExtra({
        ...unit,
        step: topic.value === '' ? null : topic.value,
        question: question.value.trim(),
      })
      topic.value = ''
      question.value = ''
    }
    opened.value = false
    await load()
  } catch (cause) {
    notice.value = errorMessage(cause, '추가 학습 자료를 만들지 못했어요. 다시 시도해 주세요.')
  } finally {
    sending.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => {
  window.clearTimeout(timer)
  controller.abort()
})
</script>

<template>
  <section class="study-extras" aria-labelledby="study-extras-title">
    <h4 id="study-extras-title">추가 학습 자료</h4>
    <p v-if="failed" role="alert">
      추가 학습 자료를 불러오지 못했어요.
      <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
    </p>
    <ul v-if="extras.length" aria-live="polite">
      <li v-for="extra in extras" :key="extra.id" :class="extra.status.toLowerCase()">
        <span>
          <strong v-if="extra.status === 'READY'">{{ extra.title }}</strong>
          <strong v-else>
            {{ extra.status === 'CREATING' ? '자료를 만들고 있어요…' : '자료를 만들지 못했어요' }}
          </strong>
          <small v-if="extra.question">{{ extra.question }}</small>
        </span>
        <button
          v-if="extra.status === 'READY'"
          class="quiet-button"
          type="button"
          :aria-label="`${extra.title} PDF 다운받기`"
          :disabled="Boolean(saving)"
          @click="download(studyPdf.extra(extra.id), {}, `${extra.title}.pdf`)"
        >
          {{ saving === studyPdf.extra(extra.id) ? '준비 중…' : '다운받기' }}
        </button>
      </li>
    </ul>

    <form v-if="opened" @submit.prevent="create">
      <fieldset v-if="questions" :disabled="sending">
        <legend>어떤 자료가 필요한가요?</legend>
        <label class="extra-choice">
          <input ref="first" v-model="kind" type="radio" name="kind" value="CONCEPT" />
          <span
            ><strong>개념</strong
            ><small>이해가 안 되는 내용을 AI가 쉽게 풀어 써 드려요.</small></span
          >
        </label>
        <label class="extra-choice">
          <input v-model="kind" type="radio" name="kind" value="QUESTIONS" />
          <span
            ><strong>문제</strong
            ><small>난이도를 고르면 문제은행에서 10문제를 뽑아 드려요.</small></span
          >
        </label>
      </fieldset>

      <template v-if="kind === 'CONCEPT'">
        <label class="schedule-field">
          어떤 내용이 어려웠나요?
          <select v-model="topic" name="topic" :disabled="sending">
            <option value="">잘 모르겠어요</option>
            <option v-for="(title, index) in topics" :key="title" :value="index">
              {{ title }}
            </option>
          </select>
        </label>
        <label class="schedule-field">
          모르는 점을 적어 주세요
          <textarea
            v-model="question"
            name="question"
            rows="3"
            :maxlength="QUESTION_MAX"
            :disabled="sending"
            placeholder="예: LEFT JOIN과 INNER JOIN의 결과가 왜 다른지 모르겠어요."
            required
          ></textarea>
          <small>{{ question.length }}/{{ QUESTION_MAX }}자 · 개인정보는 적지 마세요.</small>
        </label>
      </template>
      <fieldset v-else-if="kind === 'QUESTIONS'" class="extra-levels" :disabled="sending">
        <legend>난이도를 골라 주세요</legend>
        <label v-for="item in LEVELS" :key="item.value" class="extra-choice">
          <input v-model="level" type="radio" name="level" :value="item.value" />
          <strong>{{ item.label }}</strong>
        </label>
      </fieldset>

      <div class="schedule-actions agent-actions">
        <button class="quiet-button" type="button" :disabled="sending" @click="opened = false">
          취소
        </button>
        <button
          class="primary"
          type="submit"
          :disabled="sending || !kind || (kind === 'CONCEPT' && !question.trim())"
        >
          {{ sending ? '요청하는 중…' : kind === 'QUESTIONS' ? '10문제 만들기' : '개념집 만들기' }}
        </button>
      </div>
    </form>
    <p v-if="notice" class="agent-note" role="alert">{{ notice }}</p>
    <template v-if="!opened">
      <p v-if="creating" class="agent-target-note">
        보통 1분 안에 끝나요. 창을 닫아도 계속 만들고 있을게요.
      </p>
      <button
        class="quiet-button"
        type="button"
        data-open="study-extra"
        :disabled="creating"
        @click="open"
      >
        + 추가 학습 자료 만들기
      </button>
    </template>
  </section>
</template>

<style scoped>
.study-extras {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  border: 1px solid #c7a46b;
  border-radius: 6px;
  background: #fffaf0;
}
h4,
p {
  margin: 0;
}
h4 {
  font-size: 16px;
}
ul {
  display: grid;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-left: 10px;
  border-left: 3px solid #2f7d4a;
  overflow-wrap: anywhere;
}
li.creating {
  border-color: #c7a46b;
}
li.failed {
  border-color: #9e3c32;
}
li > span {
  display: grid;
  flex: 1;
  gap: 2px;
  min-width: 0;
}
li .quiet-button {
  flex: none;
  width: auto;
  min-width: 72px;
}
li small {
  color: var(--soft);
  font-size: 13px;
}
form,
fieldset {
  display: grid;
  gap: 10px;
}
fieldset {
  gap: 6px;
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}
legend {
  margin-bottom: 6px;
  padding: 0;
  font-size: 14px;
}
.extra-choice {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 48px;
  padding: 6px 12px;
  border: 1px solid #d9c5a6;
  border-radius: 6px;
  cursor: pointer;
}
.extra-choice:has(:checked) {
  border-color: #9e3c32;
  background: #fff1e2;
}
.extra-choice input {
  flex: none;
  width: 18px;
  height: 18px;
  margin: 0;
  accent-color: #9e3c32;
}
.extra-choice span {
  display: grid;
  min-width: 0;
}
.extra-choice small {
  color: var(--soft);
  font-size: 13px;
}
.extra-levels {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.extra-levels legend {
  grid-column: 1 / -1;
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
