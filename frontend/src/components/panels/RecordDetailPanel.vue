<script setup>
// 수련 상세: 수련록·기록 찾기에서 연 회차, 또는 방금 마친 수련의 결과를 보여 줘요.
import { computed } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'
import { RECORD_PANELS, useYardStore } from '@/stores/yard'
import RoundDetail from './RoundDetail.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const training = useTrainingStore()
const yard = useYardStore()

const finished = props.origin === 'session-finish'
const parent = RECORD_PANELS.has(props.origin) ? props.origin : 'records'

const entry = computed(() =>
  finished ? training.result?.entry : journal.records[Number(props.record)],
)
const index = computed(() =>
  finished ? journal.records.indexOf(entry.value) : Number(props.record ?? -1),
)

const backLabel = parent === 'record-search' ? '‹ 검색 결과' : '‹ 수련록'

function back() {
  if (finished && entry.value) {
    yard.openPanel(parent, { recordDate: journal.recordDate(entry.value) })
  } else {
    yard.openPanel(parent, { origin: parent })
  }
}

// 방금 마친 수련이면 저장 실패 안내, 계획 완료 처리, 다음 계획 수련 준비를 보여 줘요.
const finish = computed(() => {
  if (!finished || !training.result || training.result.entry.status === 'DISCARDED') return null
  const { entry: record, saved, completed } = training.result
  const plan = saved ? journal.getPlan(record.planId) : undefined
  const next = saved && record.target !== null ? journal.nextPlan(record.planId) : undefined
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
  <p v-if="entry?.status === 'DISCARDED'" class="hint">1초 미만 수련은 수련록에 남기지 않아요.</p>
  <div v-else class="record-detail-body">
    <RoundDetail :record="entry ?? null" :index="index" />
  </div>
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
        @click="yard.openPanel('prepare', { plan: finish.next.id })"
      >
        다음 계획 수련 준비 ›
      </button>
    </template>
  </div>
</template>
