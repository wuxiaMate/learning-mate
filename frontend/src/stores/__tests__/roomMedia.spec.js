import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useRoomMediaStore } from '../roomMedia'

const sockets = []
const livekit = vi.hoisted(() => ({
  connect: vi.fn(),
  disconnect: vi.fn(),
  publishTrack: vi.fn(),
  unpublishTrack: vi.fn(),
}))

vi.mock('livekit-client', () => ({
  Room: class {
    localParticipant = livekit
    connect = livekit.connect
    disconnect = livekit.disconnect
    on() {}
  },
  RoomEvent: {
    TrackSubscribed: 'trackSubscribed',
    TrackUnsubscribed: 'trackUnsubscribed',
    Disconnected: 'disconnected',
  },
  Track: { Kind: { Video: 'video' }, Source: { Camera: 'camera' } },
}))

class FakeSocket {
  static OPEN = 1
  readyState = FakeSocket.OPEN
  send = vi.fn()
  constructor(url) {
    this.url = url
    sockets.push(this)
  }
  close() {
    this.closed = true
  }
  hello() {
    this.message({ type: 'hello', memberId: 'member' })
  }
  message(message) {
    this.onmessage({ data: JSON.stringify(message) })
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

  it('LiveKit에 카메라 트랙 하나를 발행하고 그 카메라의 분석 결과를 표시해요', async () => {
    const track = { addEventListener: vi.fn(), stop: vi.fn() }
    const stream = { getVideoTracks: () => [track], getTracks: () => [track] }
    const getUserMedia = vi.fn().mockResolvedValue(stream)
    vi.stubGlobal('navigator', { mediaDevices: { getUserMedia } })
    livekit.connect.mockResolvedValue(undefined)
    livekit.unpublishTrack.mockResolvedValue(undefined)
    livekit.publishTrack.mockResolvedValue({ track, trackSid: 'TR_test' })
    const media = useRoomMediaStore()
    media.connect({ ...entry, videoAgreed: true })
    sockets[0].message({
      type: 'hello',
      memberId: 'member',
      media: { url: 'ws://localhost:7880', token: 'test-token', canPublish: true },
    })
    await vi.dynamicImportSettled()
    expect(getUserMedia).toHaveBeenCalledTimes(1)
    expect(livekit.publishTrack).toHaveBeenCalledWith(track, { source: 'camera', videoCodec: 'h264' })
    expect(sockets[0].send).toHaveBeenCalledWith(
      JSON.stringify({ type: 'camera', enabled: true, trackSid: 'TR_test' }),
    )
    sockets[0].message({ type: 'analysis', presence: 'PRESENT', usingPhone: true })
    expect(media.analysis.usingPhone).toBe(true)
    media.stopCamera()
    expect(livekit.unpublishTrack).toHaveBeenCalledWith(track)
    expect(media.analysis).toBeNull()
    expect(track.stop).toHaveBeenCalled()
  })
})
