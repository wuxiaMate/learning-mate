<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getStudyProgress, saveStudyResult } from '@/api/studyAgent'
import { errorMessage } from '@/api/errors'
import { SERVICE_TIME_ZONE, formatDuration } from '@/lib/dates'

const props = defineProps({ stage: { type: Number, required: true } })
const emit = defineEmits(['saving'])
const history = ref(null)
const notice = ref('')
const saving = ref(false)
const editing = ref(null)
const feedback = ref({})
const limit = ref(5)
const labels = { DONE: '완료', RETRY: '다시 학습', PENDING: '진행·예정' }
const changes = { CREATE: '처음 담은 계획', EDIT: '직접 수정', SHIFT: '자동 이동' }
const dateTime = new Intl.DateTimeFormat('ko-KR', {
  timeZone: SERVICE_TIME_ZONE,
  year: 'numeric',
  month: 'short',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
const date = (value) => dateTime.format(new Date(value))
const current = (item) => item.revisions.at(-1)
const entries = computed(() => history.value?.entries ?? [])
const counts = computed(() =>
  Object.keys(labels)
    .map((key) => labels[key] + ' ' + entries.value.filter((e) => e.status === key).length + '건')
    .join(' · '),
)
let controller

async function load() {
  controller?.abort()
  const request = new AbortController()
  controller = request
  try {
    const data = await getStudyProgress(props.stage, request.signal)
    if (!request.signal.aborted) history.value = data
  } catch (cause) {
    if (!request.signal.aborted)
      notice.value = errorMessage(cause, '학습 이력을 불러오지 못했어요.')
  }
}

watch(
  () => props.stage,
  () => {
    history.value = null
    notice.value = ''
    editing.value = null
    limit.value = 5
    void load()
  },
  { immediate: true },
)
onBeforeUnmount(() => controller?.abort())

function edit(entry) {
  editing.value = entry.planId
  feedback.value = { outcome: entry.outcome, score: entry.score, weakSubject: entry.weakSubject }
  notice.value = ''
}

async function save() {
  if (saving.value) return
  saving.value = true
  emit('saving', true)
  try {
    await saveStudyResult(editing.value, {
      ...feedback.value,
      score: feedback.value.score === '' ? null : feedback.value.score,
    })
    editing.value = null
    notice.value = '저장했어요. 다음 계획을 짤 때 반영해요.'
    await load()
  } catch (cause) {
    notice.value = errorMessage(cause, '결과를 저장하지 못했어요.')
  } finally {
    saving.value = false
    emit('saving', false)
  }
}
</script>

<template>
  <section class="agent-history">
    <details v-if="entries.length">
      <summary>지난 수련과 학습 결과 · {{ counts }}</summary>
      <p>
        필기와 실기 이력은 따로 관리해요. 자동 판정은 목표 순공 시간을 채우거나 점수를 등록하면
        완료, 종료 시각이 지났는데 목표를 못 채우면 다시 학습으로 표시해요.
      </p>
      <details v-for="entry in entries.slice(0, limit)" :key="entry.planId" class="history-row">
        <summary>
          <span class="agent-tag">{{ labels[entry.status] }}</span>
          {{ date(current(entry).start) }} · {{ entry.mode }}
          <strong>{{ current(entry).title }}</strong>
          <small
            >순공 {{ formatDuration(entry.seconds * 1000) }} / 목표 {{ current(entry).minutes }}분
            <template v-if="entry.score != null"> · {{ entry.score }}점</template>
            <template v-if="entry.revisions.length > 1">
              · 변경 {{ entry.revisions.length - 1 }}회</template
            >
          </small>
        </summary>
        <p v-if="entry.detail">처음 제안한 방법 · {{ entry.detail }}</p>
        <ol>
          <li v-for="(rev, i) in entry.revisions" :key="i">
            <b>{{ changes[rev.kind] }}</b> · {{ date(rev.changedAt) }}
            <div>{{ rev.title }} · {{ rev.minutes }}분</div>
            <div>{{ date(rev.start) }} ~ {{ date(rev.end) }}</div>
            <small
              >{{ [rev.subject, rev.exam].filter(Boolean).join(' · ') }}
              <template v-if="i && rev.color !== entry.revisions[i - 1].color">색상 변경</template>
            </small>
          </li>
        </ol>
        <form v-if="editing === entry.planId" @submit.prevent="save">
          <label
            >달성 결과
            <select v-model="feedback.outcome">
              <option value="AUTO">자동 판정</option>
              <option value="DONE">완료</option>
              <option value="RETRY">다시 학습</option>
            </select>
          </label>
          <label v-if="entry.mode === '모의고사'"
            >점수
            <input
              v-model.number="feedback.score"
              type="number"
              min="0"
              max="100"
              placeholder="0~100"
            />
          </label>
          <label
            >취약 과목
            <select v-model="feedback.weakSubject">
              <option :value="null">선택 안 함</option>
              <option v-for="subject in history.subjects" :key="subject.code" :value="subject.code">
                {{ subject.name }}
              </option>
            </select>
          </label>
          <button type="submit" class="quiet-button" :disabled="saving">결과 저장</button>
          <button type="button" class="side-text-button" @click="editing = null">취소</button>
        </form>
        <button v-else type="button" class="side-text-button" @click="edit(entry)">
          학습 결과 입력·수정
        </button>
      </details>
      <button
        v-if="limit < entries.length"
        type="button"
        class="side-text-button"
        @click="limit += 5"
      >
        이력 더 보기
      </button>
    </details>
    <p v-else-if="history">
      이번에 담은 계획부터 수정 내역과 순공 시간을 기록해 다음 계획에 반영해요.
    </p>
    <p v-if="notice" role="status">{{ notice }}</p>
  </section>
</template>

<style scoped>
.agent-history {
  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
summary {
  cursor: pointer;
  color: var(--ink);
}
p {
  margin: 4px 0;
  color: var(--soft);
}
.history-row {
  border-top: 1px solid var(--line);
  padding: 8px 0;
}
.history-row strong,
.history-row small {
  display: block;
}
ol {
  padding-left: 20px;
}
li + li {
  margin-top: 8px;
}
form {
  display: flex;
  align-items: end;
  flex-wrap: wrap;
  gap: 8px;
}
label {
  display: grid;
  min-width: 0;
}
select,
input {
  min-width: 0;
  max-width: 100%;
  border: 1px solid var(--line);
  padding: 6px;
  color: inherit;
  background: transparent;
  font: inherit;
}
</style>
