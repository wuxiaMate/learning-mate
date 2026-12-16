# RoundDetail.vue · FC-RC-110-004

[원본](../../../frontend/src/components/panels/RoundDetail.vue) · [작업 기록](../README.md)

긴 메모를 줄바꿈하고 편집 중 중복 표시를 막는다. 본인 수련 상세에서 저장 메모 다시 표시에 사용한다.

## 핵심 구현

```vue
<script setup>
// … 기존 구현 생략
import { computed, nextTick, ref } from 'vue'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { hasTimeline, recordEvents } from '@/lib/records'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useJournalStore } from '@/stores/journal'
import { rewardNote } from '@/stores/training'
import RecordEditForm from './RecordEditForm.vue'
import RecordTimelapse from './RecordTimelapse.vue'
import RecordTimeline from './RecordTimeline.vue'
// … 기존 구현 생략
async function onVideoDeleted() {
  message.value = '영상을 삭제했어요.'
  await nextTick()
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
      :hidden="!message || editing"
    >
      {{ message }}
    </p>
<!-- 수정 · 긴 메모를 줄바꿈하고 편집 중 중복 표시를 막는다 -->
    <section v-if="record.note && !editing" class="record-detail-section">
      <h4>수련 메모</h4>
      <p class="record-note">{{ record.note }}</p>
    </section>
    <dl class="overview-totals record-detail-metrics">
      <div v-for="[label, value] in metrics" :key="label">
        <dt>{{ label }}</dt>
        <dd>{{ value }}</dd>
      </div>
<!-- … 기존 구현 생략 -->
      <RecordTimelapse :name="record.name" :index="index" @deleted="onVideoDeleted" />
    </section>
  </template>
</template>

<style scoped>
.record-note {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
```
