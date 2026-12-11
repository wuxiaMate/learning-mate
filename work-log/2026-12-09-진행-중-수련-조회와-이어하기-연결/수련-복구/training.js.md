# training.js

[원본 파일](../../../frontend/src/stores/training.js)

## 역할과 변경 내용

일치하는 로컬 저장분으로 복구하며 공백을 순공에 추가하지 않는다. 복구 후 타이머를 다시 켜고, 브라우저에서 이미 마친 세션은 식별자를 보관해 복구를 막는다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { reconcileSubjectLink } from '@/lib/subjectLinks'
import { useJournalStore } from './journal'

// ... 기존 구현 생략

  function togglePause() {
    const current = session.value
    if (!current) return
    if (current.target !== null && currentElapsed() >= current.target) return
    if (current.started === null) {
      current.started = performance.now()
      current.gapExcluded = false
      current.events.push({ label: '수련 재개', time: Date.now() })
      if (timer === null) runTimer()
    } else {
      current.accumulated = currentElapsed()
      current.started = null
      current.events.push({ label: '수동 일시정지', time: Date.now() })
    }
    tick.value = performance.now()
    save()
  }

// ... 기존 구현 생략

  function finish() {
    const current = session.value
    if (!current) return null
    const journal = useJournalStore()
    const duration = currentElapsed()
    if (current.sessionId) {
      try {
        localStorage.setItem(storageKey.value + ':finished', current.sessionId)
      } catch {
        // 저장소가 막히면 현재 화면의 출관 결과로만 식별해요.
      }
    }
    const { name, subject, subjectId, startedAt, tag, exam, target, mode, planId, events } = current
    stopTimer()
    session.value = null
    const { reward, bonus, penalized } = trainingReward(duration, target)
    const entry = {
      name,
      subject,
      ...(subjectId === undefined ? {} : { subjectId }),
      startedAt,
      duration,
      tag,
      exam,
      target,
      mode,
      planId,
      reward,
      bonus,
      penalized,
      events: [...events, { label: target === null ? '운기 조식 종료' : '출관', time: Date.now() }],
    }
    const saved = journal.addRecord(entry)
    // 수련록에 들어간 기록(반응형)을 붙잡아 두면 상세 화면에서 고친 내용이 바로 보여요.
    const index = journal.records.indexOf(entry)
    result.value = {
      entry: index >= 0 ? journal.records[index] : entry,
      sessionId: current.sessionId,
      saved,
      completed: false,
    }
    save()
    sceneActive.value = false
    return result.value
  }

// ... 기존 구현 생략

  function wasFinishedLocally(sessionId) {
    if (result.value?.sessionId === sessionId) return true
    try {
      return localStorage.getItem(storageKey.value + ':finished') === sessionId
    } catch {
      return false
    }
  }

  function restoreActive(remote) {
    const matching = session.value?.sessionId === remote.id ? session.value : null
    const lastSeen = Math.max(Date.parse(remote.lastSeenAt), matching?.savedAt ?? 0)
    if (!matching) {
      const startedAt = Date.parse(remote.startedAt)
      session.value = {
        sessionId: remote.id,
        name: remote.title,
        mode: 'manual',
        target: remote.targetSeconds === null ? null : remote.targetSeconds * 1000,
        environment: { place: remote.placeCode.toLowerCase() },
        startedAt,
        savedAt: lastSeen,
        accumulated: 0,
        started: null,
        events: [{ label: '수련 시작', time: startedAt }],
      }
    }
    session.value.gapExcluded ||= Date.now() - lastSeen > RECOVERY_GAP_MS
    sceneActive.value = false
    stopTimer()
  }

  function discardRecovery() {
    stopTimer()
    sceneActive.value = false
    session.value = null
    save()
  }
```
