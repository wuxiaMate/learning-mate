# 기록 탐색

[원본 frontend/src/components/panels/RecordsPanel.vue](../../../frontend/src/components/panels/RecordsPanel.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

월간 수련록에서 찾기로 이동하는 단추를 노출해 검색과 월간 보기를 구분한다.

## 핵심 코드

```vue
<!-- 수정 · 기록 탐색 -->
<script setup>
// ... 기존 구현 생략
import { PANEL_PROPS } from '@/lib/panel'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'
import RecordSession from './RecordSession.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()
// ... 기존 구현 생략
</script>

<template>
  <button
    v-if="!view.searching"
    class="quiet-button"
    type="button"
    @click="yard.openPanel('record-search')"
  >
    기록 찾기
  </button>
<!-- ... 기존 구현 생략 -->
</template>
```
