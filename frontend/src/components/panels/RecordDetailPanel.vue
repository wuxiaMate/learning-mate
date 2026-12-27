<script setup>
// 수련 상세: 수련록에서 연 회차, 또는 방금 마친 수련의 결과를 보여 줘요.
import { computed } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { trainingRecordDetail } from '@/lib/records'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RealmPromotion from './RealmPromotion.vue'
import RoundDetail from './RoundDetail.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const finished = props.origin === 'session-finish'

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

const backLabel = finished ? '연무장으로' : '‹ 수련록'

function back() {
  if (finished && entry.value) {
    yard.closePanel()
  } else {
    yard.openPanel('records', { origin: 'records' })
  }
}

// 방금 마친 수련을 이 기기에 저장하지 못했을 때만 다시 저장을 안내해요.
const saveFailed = computed(
  () => finished && training.result?.saved === false && entry.value?.status !== 'DISCARDED',
)

function retry() {
  if (training.retrySave()) yard.openPanel('record-detail', { origin: 'session-finish' })
}
</script>

<template>
  <button
    class="side-text-button account-back"
    type="button"
    data-record-detail-back
    data-open="records"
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
  <div v-if="saveFailed" class="side-list-row">
    <p role="status">수련 기록을 저장하지 못했어요.</p>
    <button class="quiet-button" type="button" data-action="retry-record" @click="retry">
      다시 저장
    </button>
  </div>
</template>
