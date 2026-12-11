# training.js

로컬 체크포인트 없이 복구할 때도 서버 계획 ID를 수련에 연결한다. [원본 파일](../../../frontend/src/stores/training.js)

```javascript
// 수정
import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { errorCode, errorMessage, NETWORK_ERROR } from '@/api/errors'
import { createSessionEventOutbox } from '@/api/sessionEvents'
import { endFocusSession } from '@/api/sessions'
// … 기존 구현 생략

// 수정
  function restoreActive(remote) {
    const matching = session.value?.sessionId === remote.id ? session.value : null
    const lastSeen = Math.max(Date.parse(remote.lastSeenAt), matching?.savedAt ?? 0)
    if (!matching) {
      const startedAt = Date.parse(remote.startedAt)
      session.value = {
        sessionId: remote.id,
        name: remote.title,
        ...(remote.planId ? { planId: remote.planId } : {}),
        mode: 'manual',
        target: remote.targetSeconds === null ? null : remote.targetSeconds * 1000,
        environment: { place: remote.placeCode.toLowerCase() },
        startedAt,
        savedAt: lastSeen,
// … 기존 구현 생략
```
