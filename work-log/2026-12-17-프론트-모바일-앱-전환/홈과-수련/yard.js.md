# 패널 탐색과 복구

[원본 frontend/src/stores/yard.js](../../../frontend/src/stores/yard.js) · [작업 기록](../README.md)

## 역할과 변경 내용

부모 화면의 옵션과 기록 조회 상태를 보관한다. 완료한 입장이나 수련 종료로 돌아가지 않도록 경로를 한정한다.

## 핵심 코드

```javascript
// 수정 · 패널 탐색과 복구
import { computed, reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { scheduleDate } from '@/lib/plans'
import { errorCode, errorMessage } from '@/api/errors'
import { getActiveFocusSession, getAutoEndedFocusSession } from '@/api/sessions'
import { useAuthStore } from './auth'
import { useJournalStore } from './journal'
import { useRoomsStore } from './rooms'
import { useTrainingStore } from './training'
// ... 기존 구현 생략
export const useYardStore = defineStore('yard', () => {
  const panel = reactive({ open: false, name: '', options: {}, key: 0 })
// ... 기존 구현 생략
  const trail = ref([])
  const canGoBack = computed(() => trail.value.length > 0)
  const children = {
    training: ['prepare', 'breathing'],
    schedule: ['taxonomy', 'study-agent', 'prepare'],
    taxonomy: ['taxonomy-edit', 'exam-edit'],
    records: ['record-search', 'record-detail', 'record-edit'],
    'record-search': ['record-detail', 'record-edit'],
    growth: ['story'],
    story: ['prepare'],
    together: ['together-create', 'together-join'],
    'together-room': ['together-notice', 'together-join', 'prepare'],
  }

  function backPanel() {
    const previous = trail.value.at(-1)
    if (!previous) return closePanel()
    showPanel(previous.name, previous.options)
  }

  function showPanel(name, options = {}) {
    const journal = useJournalStore()
    if (!isKnown(name)) return
    const index = trail.value.findIndex((item) => item.name === name)
    if (!panel.open) trail.value = []
    else if (index >= 0) {
      const [parent] = trail.value.splice(index)
      if (parent.view) recordView.value = parent.view
      if (RECORD_PANELS.has(name)) options = { ...options, origin: name }
    } else if (children[panel.name]?.includes(name)) {
      const parentOptions = name === 'exam-edit' ? { tab: 'exams' } : panel.options
      trail.value.push({ name: panel.name, options: parentOptions, view: recordView.value })
    } else if (
      name !== panel.name &&
      !(name === 'together-join' && panel.name === 'together-create')
    ) {
      trail.value = []
    }
// ... 기존 구현 생략
    panel.key += 1
    panel.open = true
    setCurrent(name, origin)
  }
// ... 기존 구현 생략
})
```
