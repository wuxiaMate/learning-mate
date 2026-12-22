import { reactive } from 'vue'
import { defineStore } from 'pinia'

const RECONNECT_WINDOW_MS = 120_000
const RETRY_MS = 2500
const CLOSED = Object.freeze({ state: 'idle', rosterRevision: 0, focusRevision: 0 })

function socketAddress(roomId, participationId) {
  const url = new URL('/api/room-socket', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  url.search = new URLSearchParams({ roomId, participationId }).toString()
  return url
}

/**
 * 입장한 수련방의 실시간 연결
 * - 방마다 소켓을 하나씩 유지해 여러 방에 동시에 입장
 * - state: connecting → connected → reconnecting(끊김, 2분까지 재시도) → expired
 *          replaced는 같은 계정의 다른 탭이 이 방에 연결한 상태
 * - rosterRevision·focusRevision이 오르면 화면이 방 현황을 다시 조회
 */
export const useRoomConnectionsStore = defineStore('roomConnections', () => {
  const statuses = reactive({})
  const links = new Map()

  function statusOf(roomId) {
    return statuses[roomId] ?? CLOSED
  }

  function connect({ roomId, participationId }) {
    const current = links.get(roomId)
    if (
      current?.participationId === participationId &&
      ['connecting', 'connected', 'reconnecting'].includes(statusOf(roomId).state)
    )
      return
    disconnect(roomId)
    if (!participationId) return
    const link = { roomId, participationId, disconnectedAt: null }
    links.set(roomId, link)
    statuses[roomId] = { ...CLOSED }
    open(link)
  }

  function open(link) {
    const status = statuses[link.roomId]
    status.state = link.disconnectedAt === null ? 'connecting' : 'reconnecting'
    const socket = new WebSocket(socketAddress(link.roomId, link.participationId))
    link.socket = socket
    const isCurrent = () => links.get(link.roomId) === link && link.socket === socket

    socket.onmessage = ({ data }) => {
      if (!isCurrent()) return
      const { type } = JSON.parse(data)
      if (type === 'hello') {
        status.state = 'connected'
        clearTimeout(link.expiryTimer)
        link.disconnectedAt = null
      } else if (type === 'peers') status.rosterRevision++
      else if (type === 'focus') status.focusRevision++
    }
    socket.onclose = ({ reason }) => {
      if (!isCurrent()) return
      if (reason === 'replaced') {
        clearTimeout(link.expiryTimer)
        status.state = 'replaced'
        return
      }
      if (link.disconnectedAt === null) {
        link.disconnectedAt = Date.now()
        link.expiryTimer = setTimeout(() => expire(link), RECONNECT_WINDOW_MS)
      }
      status.state = 'reconnecting'
      link.retryTimer = setTimeout(() => {
        if (isCurrent()) open(link)
      }, RETRY_MS)
    }
  }

  function release(link) {
    clearTimeout(link.retryTimer)
    clearTimeout(link.expiryTimer)
    const { socket } = link
    link.socket = undefined
    socket?.close()
  }

  function expire(link) {
    if (links.get(link.roomId) !== link) return
    release(link)
    statuses[link.roomId].state = 'expired'
  }

  function disconnect(roomId) {
    const link = links.get(roomId)
    if (!link) return
    links.delete(roomId)
    delete statuses[roomId]
    release(link)
  }

  function disconnectAll() {
    for (const roomId of links.keys()) disconnect(roomId)
  }

  return { statusOf, connect, disconnect, disconnectAll }
})
