<script setup>
// 수련 상세: 수련록·기록 찾기에서 연 회차, 또는 방금 마친 수련의 결과를 보여 줘요.
import { computed, ref, watch } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecordDetail } from '@/lib/records'
import { getNextPlan, getPlan, getSchedule } from '@/api/plans'
import { planFromResponse, scheduleDate } from '@/lib/plans'
import { formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { RECORD_PANELS, useYardStore } from '@/stores/yard'
import RealmPromotion from './RealmPromotion.vue'
import RoundDetail from './RoundDetail.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const finished = props.origin === 'session-finish'
const parent = RECORD_PANELS.has(props.origin) ? props.origin : 'records'

const recordId = computed(() => {
  if (finished) return null
  const key = String(props.record ?? '')
  return key.includes('-') ? key : null
})
const detail = useApiQuery(
  recordId,
  (id, signal) => (id ? getRecord(id, signal) : null),
  '수련 상세를 불러오지 못했어요.',
)
const localEntry = computed(() => {
  if (finished) return training.result?.entry
  return recordId.value
    ? journal.records.find((record) => record.sessionId === recordId.value)
    : journal.records[Number(props.record)]
})
const entry = computed(() => {
  if (detail.data.value?.record.id === recordId.value)
    return trainingRecordDetail(detail.data.value, localEntry.value)
  return finished || !recordId.value ? localEntry.value : null
})
// 방금 마친 수련으로 경지가 오른 경우에만 연출
const promotion = computed(() => (finished && entry.value?.rewardDecision?.promotion) || null)
const index = computed(() => journal.records.indexOf(localEntry.value))

const nextServerPlan = ref(undefined)
const planProgress = ref(null)
watch(
  () => (finished ? entry.value?.planId : null),
  async (id, _, onCleanup) => {
    planProgress.value = null
    if (!id || !entry.value?.endedAt) return
    const request = new AbortController()
    onCleanup(() => request.abort())
    try {
      const plan = await getPlan(id, request.signal)
      const date = scheduleDate(plan.startsAt)
      const schedule = await getSchedule(date, date, request.signal)
      if (request.signal.aborted) return
      const summary = schedule.plans.find((row) => row.plan.id === id)
      if (summary)
        planProgress.value = {
          actual: summary.actualFocusSeconds * 1000,
          target: plan.targetMinutes * 60_000,
        }
    } catch {
      // 계획이 삭제됐거나 조회할 수 없으면 현재 수련의 확정값을 표시해요.
    }
  },
  { immediate: true },
)
watch(
  () => (finished ? entry.value?.endedAt : null),
  async (endedAt, _, onCleanup) => {
    nextServerPlan.value = undefined
    if (!endedAt || entry.value?.status !== 'ENDED') return
    const request = new AbortController()
    onCleanup(() => request.abort())
    try {
      const next = await getNextPlan(endedAt, request.signal)
      if (!request.signal.aborted) nextServerPlan.value = next ? planFromResponse(next) : null
    } catch {
      // 기존 로컬 일정은 서버 조회 실패 시에도 열 수 있어요.
    }
  },
  { immediate: true },
)

const backLabel = finished ? '연무장으로' : parent === 'record-search' ? '‹ 검색 결과' : '‹ 수련록'

function back() {
  if (finished && entry.value) {
    yard.closePanel()
  } else {
    yard.openPanel(parent, { origin: parent })
  }
}

// 방금 마친 수련이면 저장 실패 안내, 계획 완료 처리, 다음 계획 수련 준비를 보여 줘요.
const finish = computed(() => {
  if (!finished || !training.result || training.result.entry.status === 'DISCARDED') return null
  const { entry: record, saved, completed } = training.result
  const plan = saved ? journal.getPlan(record.planId) : undefined
  const next =
    saved &&
    (record.planId || record.target !== null) &&
    (nextServerPlan.value === undefined ? journal.nextPlan(record.planId) : nextServerPlan.value)
  return { saved, completed, plan, next, hidden: saved && !plan && !next }
})

function retry() {
  if (training.retrySave()) yard.openPanel('record-detail', { origin: 'session-finish' })
}
</script>

<template>
  <button
    class="side-text-button account-back"
    type="button"
    data-record-detail-back
    :data-open="parent"
    @click="back"
  >
    {{ backLabel }}
  </button>
  <RealmPromotion v-if="promotion" :promotion="promotion" />
  <p v-if="entry?.status === 'DISCARDED'" class="hint">1초 미만 수련은 수련록에 남기지 않아요.</p>
  <div v-else class="record-detail-body">
    <p v-if="!entry && detail.loading.value" class="hint" role="status">
      수련 상세를 불러오는 중이에요.
    </p>
    <div v-else-if="!entry && detail.error.value" class="hint" role="alert">
      {{ detail.error.value }}
      <button class="side-text-button" type="button" @click="detail.refresh">다시 시도</button>
    </div>
    <RoundDetail v-else :record="entry ?? null" :index="index" @saved="detail.refresh" />
  </div>
  <p v-if="finished && entry?.pushedPlanCount" class="hint" role="status">
    계획 {{ entry.pushedPlanCount }}개가 뒤로 밀렸어요.
  </p>
  <p v-if="finished && entry?.planId && entry.target" class="hint">
    연결한 계획 순공 {{ formatDuration(planProgress?.actual ?? entry.duration) }} / 목표
    {{ formatDuration(planProgress?.target ?? entry.target) }}
  </p>
  <div class="side-inline-links" data-record-finish-actions :hidden="!finish || finish.hidden">
    <template v-if="finish">
      <div class="side-list-row" data-record-save-error :hidden="finish.saved">
        <p role="status">수련 기록을 저장하지 못했어요.</p>
        <button class="quiet-button" type="button" data-action="retry-record" @click="retry">
          다시 저장
        </button>
      </div>
      <button
        class="side-text-button"
        type="button"
        data-action="complete-plan"
        :hidden="!finish.plan"
        :disabled="finish.completed"
        @click="training.markPlanCompleted()"
      >
        {{ finish.completed ? '계획 완료' : '계획 완료 처리' }}
      </button>
      <button
        class="side-text-button"
        type="button"
        data-open="prepare"
        data-next-plan
        :hidden="!finish.next"
        @click="yard.openPanel('prepare', { plan: finish.next })"
      >
        다음 계획 수련 준비 ›
      </button>
    </template>
  </div>
</template>
