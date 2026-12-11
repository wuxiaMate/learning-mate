# RecordDetailPanel.vue

1초 미만 수련에는 수련록에 남기지 않는다는 안내를 보여줘요. [원본 파일](../../../frontend/src/components/panels/RecordDetailPanel.vue)

```vue
<!-- 추가 또는 수정 -->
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
<!-- … 기존 구현 생략 -->

<!-- 추가 또는 수정 -->
  <p v-if="entry?.status === 'DISCARDED'" class="hint">1초 미만 수련은 수련록에 남기지 않아요.</p>
  <div v-else class="record-detail-body">
    <RoundDetail :record="entry ?? null" :index="index" />
<!-- … 기존 구현 생략 -->
```
