# yard.js

[원본 파일](../../../frontend/src/stores/yard.js)

방 창을 닫은 뒤 문파를 다시 누르면 접속 중인 방을 바로 연다. 초대 링크와 명시적인 목록 이동은 별도로 처리한다.

## 주요 구현

```javascript
import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { scheduleDate } from '@/lib/plans'
import { errorCode, errorMessage } from '@/api/errors'
import { getActiveFocusSession, getAutoEndedFocusSession } from '@/api/sessions'
import { useAuthStore } from './auth'
import { useJournalStore } from './journal'
// 수정
import { useRoomsStore } from './rooms'
import { useTrainingStore } from './training'

/**
 * 연무장 화면 상태: 가운데 두루마리(패널), 왼쪽 탐색, 오른쪽 위 수련 현황판,
// 기존 구현 생략
export const useYardStore = defineStore('yard', () => {
// 기존 구현 생략
   * 2. 등록된 화면일 때 수련록 보기 상태와 화면별 옵션 설정
   * 3. 편집 과목·시험과 선택한 탭을 화면에 전달하고 탐색 위치 갱신
   */
  function openPanel(name, options = {}) {
// 수정
    if (name === 'together' && !options.directory && !sessionStorage.getItem('room-invite')) {
      const current = useRoomsStore().joinedRoom
      if (current) return showPanel('together-room', { key: current })
    }
    if (name === 'prepare' || name === 'breathing') {
      if (useAuthStore().user?.id) return checkTraining(name, options)
      if (useTrainingStore().session) return showPanel('recovery')
    }
// 기존 구현 생략
})
```
