# training.js

출관 시각을 저장하고 이벤트를 전송한 뒤 서버 결과를 수련록에 반영해요. 응답을 받지 못하면 같은 시각으로 재시도해요. [원본 파일](../../../frontend/src/stores/training.js)

```javascript
// 추가 또는 수정
import { endFocusSession } from '@/api/sessions'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
// … 기존 구현 생략

// 추가 또는 수정
  async function finishOnServer() {
    const current = session.value
    if (!current?.sessionId || ending.value) return null
    const key = eventKey(current.sessionId)
    ending.value = true
    endError.value = ''
    if (!current.pendingEndAt) {
      current.accumulated = currentElapsed()
      current.started = null
      current.pendingEndAt = new Date().toISOString()
      tick.value = performance.now()
      save()
    }
    try {
      try {
        await outbox.flush(key, current.sessionId)
      } catch (cause) {
        // 다른 곳에서 먼저 끝낸 수련이라면 출관 API에서 그 결과를 다시 읽어요.
        if (errorCode(cause) !== 'SESSION_ALREADY_ENDED') throw cause
      }
      let outcome
      try {
        outcome = await endFocusSession(current.sessionId, current.pendingEndAt)
      } catch (cause) {
        if (errorCode(cause) === 'INVALID_EVENT_TIME' && session.value === current) {
          delete current.pendingEndAt
          save()
        }
        throw cause
      }
      outbox.discard(key)
      if (session.value !== current || key !== eventKey(current.sessionId)) return null
      return finish(outcome)
    } catch (cause) {
      if (session.value === current) {
        endError.value = errorMessage(cause, '출관을 확인하지 못했어요. 다시 시도해 주세요.')
      }
      return null
    } finally {
      ending.value = false
    }
  }

  /** 수련을 마치고 수련록에 남겨요. 저장 결과는 result에 담겨요. */
  function finish(outcome) {
    const current = session.value
    if (!current) return null
    const journal = useJournalStore()
    const duration = outcome ? outcome.focusSeconds * 1000 : currentElapsed()
    if (current.sessionId) {
      try {
        localStorage.setItem(storageKey.value + ':finished', current.sessionId)
      } catch {
        // 저장소가 막히면 현재 화면의 출관 결과로만 식별해요.
      }
    }
    const { name, subject, subjectId, startedAt, tag, exam, target, mode, planId, events } = current
// … 기존 구현 생략

// 추가 또는 수정
    const saved = journal.addRecord(entry)
    // 수련록에 들어간 기록(반응형)을 붙잡아 두면 상세 화면에서 고친 내용이 바로 보여요.
    const index = entry.sessionId
      ? journal.records.findIndex((record) => record.sessionId === entry.sessionId)
      : journal.records.indexOf(entry)
    result.value = {
      entry: index >= 0 ? journal.records[index] : entry,
      sessionId: current.sessionId,
      saved,
      completed: false,
// … 기존 구현 생략
```
