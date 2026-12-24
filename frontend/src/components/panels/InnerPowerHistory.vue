<script setup>
// 내공 획득 내역: 수련·퀘스트·재판정으로 바뀐 내공과 사유를 최신순으로 표시
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { getInnerPowerHistory } from '@/api/growth'
import { SERVICE_TIME_ZONE } from '@/lib/dates'
import { rewardReasons } from '@/lib/reward'

const INELIGIBLE_REASONS = {
  BELOW_MIN_FOCUS: '순공 1분 미만이라 내공 없음',
  BELOW_MIN_REWARD: '배율을 곱한 내공이 1 미만이라 내공 없음',
}
const dateFormatter = new Intl.DateTimeFormat('ko-KR', {
  timeZone: SERVICE_TIME_ZONE,
  month: 'numeric',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

const entries = ref([])
const next = ref(null)
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const request = new AbortController()

/**
 * 내역 한 쪽 불러오기
 * 1. 불러오는 중이면 무시
 * 2. 이어 볼 위치부터 20건을 받아 목록 뒤에 추가
 * 3. 실패하면 받은 목록은 유지하고 다시 시도 안내
 */
async function load() {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    const page = await getInnerPowerHistory(next.value, request.signal)
    entries.value.push(...page.entries)
    next.value = page.next
    loaded.value = true
  } catch (cause) {
    if (!request.signal.aborted)
      error.value = errorMessage(cause, '내공 획득 내역을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

/** 1. 시각을 한국 시간의 월.일 시:분으로 변환 */
function when(entry) {
  const parts = Object.fromEntries(
    dateFormatter
      .formatToParts(Date.parse(entry.occurredAt))
      .map(({ type, value }) => [type, value]),
  )
  return `${parts.month}.${parts.day} ${parts.hour}:${parts.minute}`
}

/**
 * 한 줄의 사유
 * 1. 미지급이면 받지 못한 이유, 재판정이면 다시 계산한 이유
 * 2. 나중에 재판정된 수련의 최초 지급은 그 사실만 표시
 * 3. 수련은 순공 분과 배율 사유, 퀘스트는 '퀘스트 보상'
 */
function reason(entry) {
  if (entry.type === 'NOT_ELIGIBLE') return INELIGIBLE_REASONS[entry.reasonCode] ?? '내공 없음'
  if (entry.type === 'REWARD_ADJUST') return `재판정 · ${entry.memo}`
  if (entry.type === 'QUEST_REWARD') return '퀘스트 보상'
  if (entry.adjusted) return '처음 받은 내공 (이후 재판정)'
  const reasons = rewardReasons({ ...entry, solarTerm: entry.event?.name })
  return [`순공 ${entry.baseMinutes}분`, ...reasons].join(' · ')
}

function amount(entry) {
  return (entry.amount > 0 ? '+' : '') + entry.amount.toLocaleString()
}

onMounted(load)
onBeforeUnmount(() => request.abort())
</script>

<template>
  <div class="power-history" :aria-busy="loading">
    <ol v-if="entries.length">
      <li v-for="entry in entries" :key="entry.id" :data-power-type="entry.type">
        <time :datetime="entry.occurredAt">{{ when(entry) }}</time>
        <span class="power-history-work">
          <strong>{{ entry.title }}</strong>
          <small>{{ reason(entry) }}</small>
        </span>
        <b :class="{ 'power-history-none': entry.amount <= 0 }">{{ amount(entry) }}</b>
      </li>
    </ol>
    <p v-else-if="loaded" class="journal-empty">아직 얻은 내공이 없어요. 첫 수련을 마쳐 보세요.</p>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
    <p v-else-if="loading" class="hint" role="status">내역을 불러오는 중이에요.</p>
    <button
      v-if="error || next"
      class="side-text-button"
      type="button"
      :disabled="loading"
      @click="load"
    >
      {{ error ? '다시 시도' : '더 보기' }}
    </button>
  </div>
</template>

<style scoped>
.power-history ol {
  margin: 0;
  padding: 0;
  list-style: none;
}
.power-history li {
  display: grid;
  grid-template-columns: 82px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 7px 2px;
  border-bottom: 1px solid var(--line);
}
.power-history time {
  color: var(--soft);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.power-history-work {
  display: grid;
}
.power-history-work strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.power-history-work small {
  color: var(--soft);
}
.power-history b {
  color: var(--cinnabar);
  font-variant-numeric: tabular-nums;
}
.power-history b.power-history-none {
  color: var(--soft);
}
</style>
