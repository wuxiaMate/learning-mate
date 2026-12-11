# yard.js

develop의 일정 날짜 처리와 수련 API 복구를 함께 유지한다. [원본 파일](../../../frontend/src/stores/yard.js)

```javascript
// 수정
import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { scheduleDate } from '@/lib/plans'
import { errorCode, errorMessage } from '@/api/errors'
import { getActiveFocusSession, getAutoEndedFocusSession } from '@/api/sessions'
import { useAuthStore } from './auth'
import { useJournalStore } from './journal'
import { useTrainingStore } from './training'

/**
 * 연무장 화면 상태: 가운데 두루마리(패널), 왼쪽 탐색, 오른쪽 위 수련 현황판,
// … 기존 구현 생략

// 수정
  async function checkTraining(requested, options = {}, resume) {
    const auth = useAuthStore()
    const owner = auth.user?.id
    if (!owner) return false

    const training = useTrainingStore()
    if (training.session?.pendingEndAt) {
      showPanel('end')
      return true
// … 기존 구현 생략
```
