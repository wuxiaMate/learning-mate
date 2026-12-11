# training.js

[원본 파일](../../../frontend/src/stores/training.js)

## 역할과 변경 내용

서버 세션 UUID와 시작 시각을 브라우저 수련 상태에 남긴다. 기존 호출에는 현재 시각을 사용한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import { useJournalStore } from './journal'

// ... 기존 구현 생략

  function start({
    name,
    subject = '',
    subjectId,
    tag = '',
    exam = '',
    planId = '',
    target = null,
    mode = 'manual',
    environment,
    sessionId,
    startedAt,
  }) {
    const now = startedAt ?? Date.now()
    session.value = {
      ...(sessionId === undefined ? {} : { sessionId }),
      name,
      subject,
      ...(subjectId === undefined ? {} : { subjectId }),
      tag: tag ?? '',
      exam: exam ?? '',
      planId: planId ?? '',
      target,
      mode,
      environment,
      startedAt: now,
      accumulated: 0,
      started: performance.now(),
      events: [{ label: '수련 시작', time: now }],
    }
    tick.value = performance.now()
    runTimer()
    sceneActive.value = true
    save()
  }
```
