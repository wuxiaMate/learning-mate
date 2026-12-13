# RecordDetailPanel.vue

[RecordDetailPanel.vue](../../../frontend/src/components/panels/RecordDetailPanel.vue)

RecordDetailPanel에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
const finished = props.origin === 'session-finish'
const parent = RECORD_PANELS.has(props.origin) ? props.origin : 'records'

const recordId = computed(() => {
  if (finished) return null
  const key = String(props.record ?? '')
  return key.includes('-') ? key : null
})
const detail = useApiQuery(
```

```vue
    {{ backLabel }}
  </button>
  <p v-if="entry?.status === 'DISCARDED'" class="hint">1초 미만 수련은 수련록에 남기지 않아요.</p>
  <div v-else class="record-detail-body">
    <p v-if="!entry && detail.loading.value" class="hint" role="status">
      수련 상세를 불러오는 중이에요.
    </p>
    <div v-else-if="!entry && detail.error.value" class="hint" role="alert">
      {{ detail.error.value }}
      <button class="side-text-button" type="button" @click="detail.refresh">다시 시도</button>
    </div>
```
