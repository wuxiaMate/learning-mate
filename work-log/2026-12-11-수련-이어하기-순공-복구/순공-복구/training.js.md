# training.js

로컬 기록이 없는 세션은 서버 누적 순공으로 초기화한다. 서버 마지막 수신 시각 기준으로 2분 초과 공백을 판정하고, 공백이 있으면 같은 UUID의 로컬 저장값도 서버 값으로 맞춘다. [원본 파일](../../../frontend/src/stores/training.js)

```javascript
import { defineStore } from 'pinia'

// ... 기존 구현 생략
export const useTrainingStore = defineStore('training', () => {
  // ... 기존 구현 생략
  // 수정
  function restoreActive(remote) {
    const matching = session.value?.sessionId === remote.id ? session.value : null
    const lastSeen = Date.parse(remote.lastSeenAt) || matching?.savedAt || Date.now()
    const gapExcluded = Date.now() - lastSeen > RECOVERY_GAP_MS
    const serverElapsed = Number.isFinite(remote.focusSecondsSoFar)
      ? remote.focusSecondsSoFar * 1000
      : null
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
        accumulated: serverElapsed ?? 0,
        started: null,
        events: [{ label: '수련 시작', time: startedAt }],
      }
    } else if (gapExcluded && serverElapsed !== null) {
      // 오래 끊긴 동안 저장된 로컬 시간이 서버에서 제외한 공백을 되살리지 않게 해요.
      matching.accumulated = serverElapsed
    }
    session.value.gapExcluded ||= gapExcluded
    sceneActive.value = false
    stopTimer()
  }
  // ... 기존 구현 생략
})
```
