import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useRoomMediaStore } from '../roomMedia'

const sockets = []
class FakeSocket {
  constructor(url) {
    this.url = url
    sockets.push(this)
  }
  close() {
    this.closed = true
  }
  hello() {
    this.onmessage({ data: '{"type":"hello","memberId":"member"}' })
  }
  drop(reason = '') {
    this.onclose({ reason })
  }
}

const entry = { roomId: 'room', participationId: 'entry-1', videoAgreed: false }

describe('수련방 소켓 복구', () => {
  beforeEach(() => {
    sockets.length = 0
    setActivePinia(createPinia())
    vi.useFakeTimers()
    vi.stubGlobal('WebSocket', FakeSocket)
  })

  afterEach(() => {
    vi.clearAllTimers()
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  it('연결이 끊기면 같은 입장으로 다시 연결해요', () => {
    const media = useRoomMediaStore()
    media.connect(entry)
    sockets[0].hello()
    sockets[0].drop()
    expect(media.connectionState).toBe('reconnecting')
    vi.advanceTimersByTime(2500)
    expect(sockets[1].url.searchParams.get('participationId')).toBe('entry-1')
    sockets[1].hello()
    expect(media.connectionState).toBe('connected')
    vi.advanceTimersByTime(120_000)
    expect(media.connectionState).toBe('connected')
  })

  it('다시 연결하는 소켓이 응답하지 않아도 2분 뒤 입장 만료를 표시해요', () => {
    const media = useRoomMediaStore()
    media.connect(entry)
    sockets[0].hello()
    sockets[0].drop()
    vi.advanceTimersByTime(120_000)
    expect(media.connectionState).toBe('expired')
    expect(sockets[1].closed).toBe(true)
  })

  it('다른 탭에서 같은 입장을 연결하면 이전 탭은 연결을 요청하지 않아요', () => {
    const media = useRoomMediaStore()
    media.connect(entry)
    sockets[0].hello()
    sockets[0].drop('replaced')
    vi.advanceTimersByTime(120_000)
    expect(media.connectionState).toBe('replaced')
    expect(sockets).toHaveLength(1)
  })
})
