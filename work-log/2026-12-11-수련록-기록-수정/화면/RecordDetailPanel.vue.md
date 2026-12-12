# RecordDetailPanel.vue

[RecordDetailPanel.vue](../../../frontend/src/components/panels/RecordDetailPanel.vue)

RecordDetailPanel에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
    <div v-else-if="!entry && detail.error.value" class="hint" role="alert">
      {{ detail.error.value }}
      <button class="side-text-button" type="button" @click="detail.refresh">다시 시도</button>
    </div>
    <RoundDetail v-else :record="entry ?? null" :index="index" @saved="detail.refresh" />
  </div>
  <p v-if="finished && entry?.pushedPlanCount" class="hint" role="status">
    계획 {{ entry.pushedPlanCount }}개가 뒤로 밀렸어요.
  </p>
```
