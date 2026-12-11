# sessionEvents.js

[원본 파일](../../../frontend/src/api/sessionEvents.js)

브라우저 저장소에 미전송 이벤트를 보관하고, 같은 UUID로 재시도한다. 일반 전송은 묶어서 순차 처리하고 페이지 종료 요청에는 keepalive를 사용한다.

```javascript
// 추가
import client from './client'
import { getClientDeviceId } from './sessions'

const BATCH_LIMIT = 50

async function sendBatch(sessionId, events, keepalive) {
  const path = '/sessions/' + sessionId + '/events'
  const body = { clientDeviceId: getClientDeviceId(), events }
  if (keepalive) {
    const response = await fetch('/api' + path, {
      method: 'POST',
      keepalive: true,
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
    return response.ok
  }
  await client.post(path, body, { timeout: 10000 })
  return true
}

export function createSessionEventOutbox() {
  const sending = new Map()
  const fallback = new Map()

  function read(key) {
    if (fallback.has(key)) return fallback.get(key)
    try {
      const saved = JSON.parse(localStorage.getItem(key))
      return Array.isArray(saved) ? saved : []
    } catch {
      return []
    }
  }

  function save(key, events) {
    try {
      if (events.length) localStorage.setItem(key, JSON.stringify(events))
      else localStorage.removeItem(key)
      fallback.delete(key)
    } catch {
      fallback.set(key, events)
    }
  }

  function add(key, type, source, reason) {
    const pending = read(key)
    const occurredAt = Math.max(Date.now(), Date.parse(pending.at(-1)?.occurredAt) || 0)
    save(key, [
      ...pending,
      {
        eventId: crypto.randomUUID(),
        type,
        source,
        reason,
        occurredAt: new Date(occurredAt).toISOString(),
      },
    ])
  }

  async function deliver(key, sessionId, events, keepalive) {
    if (!(await sendBatch(sessionId, events, keepalive)) || events.length === 0) return
    const delivered = new Set(events.map(({ eventId }) => eventId))
    save(
      key,
      read(key).filter(({ eventId }) => !delivered.has(eventId)),
    )
  }

  function flush(key, sessionId, { heartbeat = false, keepalive = false } = {}) {
    if (keepalive) {
      // 페이지를 닫는 요청은 진행 중인 일반 전송을 기다리지 않아요.
      const pending = read(key).slice(0, BATCH_LIMIT)
      return pending.length ? deliver(key, sessionId, pending, true) : Promise.resolve()
    }
    if (sending.has(key)) return sending.get(key)

    const task = (async () => {
      let pending = read(key).slice(0, BATCH_LIMIT)
      if (!pending.length && heartbeat) {
        await deliver(key, sessionId, [], false)
        pending = read(key).slice(0, BATCH_LIMIT)
      }
      while (pending.length) {
        await deliver(key, sessionId, pending, false)
        pending = read(key).slice(0, BATCH_LIMIT)
      }
    })().finally(() => sending.delete(key))
    sending.set(key, task)
    return task
  }

  return { add, flush }
}
```
