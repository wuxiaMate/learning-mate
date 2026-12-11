# training.js

[원본 파일](../../../frontend/src/stores/training.js)

일시정지·재개·숨김·오프라인·목표 도달을 이벤트로 변환한다. 실패 시 로컬을 일시정지하고 브라우저 출관 전에 남은 묶음을 전송한다.

```javascript
// 수정
import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { errorCode, errorMessage, NETWORK_ERROR } from '@/api/errors'
import { createSessionEventOutbox } from '@/api/sessionEvents'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import { useJournalStore } from './journal'

// ... 기존 구현 생략

export const useTrainingStore = defineStore('training', () => {
  const session = ref(null)
  // 화면을 다시 그리기 위한 시계예요. 타이머가 돌 때마다 바뀌어요.
  const tick = ref(performance.now())
  // 수련 풍경(전체 화면)을 띄우고 있는지
  const sceneActive = ref(false)
  // 방금 마친 수련의 저장 결과 (수련 상세에서 '다시 저장', '계획 완료 처리'에 써요)
  const result = shallowRef(null)
  const storageKey = ref(SESSION_STORAGE_KEY)
  const eventSyncMessage = ref('')
  const outbox = createSessionEventOutbox()
  let timer = null
  let lastCheckpoint = 0

// ... 기존 구현 생략

  function eventKey(sessionId) {
    return storageKey.value + ':events:' + sessionId
  }

  function recordEvent(current, type, source = 'USER', reason = null) {
    if (current.sessionId) outbox.add(eventKey(current.sessionId), type, source, reason)
  }

  async function syncSessionEvents(options = {}) {
    const currentId = session.value?.sessionId
    const sessionId = options.sessionId ?? currentId ?? result.value?.sessionId
    if (!sessionId) return
    const key = eventKey(sessionId)
    try {
      await outbox.flush(key, sessionId, {
        ...options,
        heartbeat: options.heartbeat && sessionId === currentId,
      })
      if (!options.keepalive && session.value?.sessionId === sessionId) eventSyncMessage.value = ''
    } catch (cause) {
      if (
        options.keepalive ||
        session.value?.sessionId !== sessionId ||
        key !== eventKey(sessionId)
      ) {
        return
      }
      const code = errorCode(cause)
      if (code === NETWORK_ERROR || cause.response?.status >= 500) {
        pauseServerSession('OFFLINE', false)
        eventSyncMessage.value = '연결이 끊겨 일시정지했어요.'
      } else {
        eventSyncMessage.value = errorMessage(cause, '수련 상태를 서버에 보내지 못했어요.')
      }
    }
  }

  function pauseServerSession(reason, send = true) {
    const current = session.value
    if (!current?.sessionId || current.started === null) return
    const now = Date.now()
    current.accumulated = currentElapsed()
    current.started = null
    current.events.push({
      label: reason === 'HIDDEN' ? '화면을 떠나 일시정지' : '연결이 끊겨 일시정지',
      time: now,
    })
    recordEvent(current, 'PAUSE', 'SYSTEM', reason)
    if (reason === 'OFFLINE') eventSyncMessage.value = '연결이 끊겨 일시정지했어요.'
    tick.value = performance.now()
    save()
    if (send) void syncSessionEvents({ keepalive: reason === 'HIDDEN' })
  }

  function runTick() {
    const current = session.value
    if (!current) return
    tick.value = performance.now()
    const duration = currentElapsed()
    if (current.target !== null && duration >= current.target && current.started !== null) {
      current.accumulated = duration
      current.started = null
      current.events.push({ label: '목표 달성', time: Date.now() })
      recordEvent(current, 'GOAL_REACHED')
      save()
    }
    if (Date.now() - lastCheckpoint >= CHECKPOINT_MS && current.started !== null) {
      save()
      lastCheckpoint = Date.now()
    }
  }

// ... 기존 구현 생략

  function togglePause() {
    const current = session.value
    if (!current) return
    if (current.target !== null && currentElapsed() >= current.target) return
    if (current.started === null) {
      if (current.sessionId && navigator.onLine === false) {
        eventSyncMessage.value = '인터넷에 연결한 뒤 수련을 이어가 주세요.'
        return
      }
      current.started = performance.now()
      current.gapExcluded = false
      current.events.push({ label: '수련 재개', time: Date.now() })
      recordEvent(current, 'FOCUS')
      if (timer === null) runTimer()
    } else {
      current.accumulated = currentElapsed()
      current.started = null
      current.events.push({ label: '수동 일시정지', time: Date.now() })
      recordEvent(current, 'PAUSE')
    }
    tick.value = performance.now()
    save()
    if (current.sessionId) void syncSessionEvents()
  }
```
