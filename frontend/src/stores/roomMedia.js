import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'

const reconnectWindow = 120_000
const iceServers = [{ urls: 'stun:stun.l.google.com:19302' }]

function socketAddress(roomId, participationId) {
  const url = new URL('/api/room-socket', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  url.search = new URLSearchParams({ roomId, participationId }).toString()
  return url
}

function stopTracks(stream) {
  stream?.getTracks().forEach((track) => track.stop())
}

export const useRoomMediaStore = defineStore('roomMedia', () => {
  const roomId = ref(null)
  const localStream = shallowRef(null)
  const remoteStreams = shallowRef({})
  const error = ref('')
  const rosterRevision = ref(0)
  const connectionState = ref('idle')
  const peers = new Map()
  let socket
  let memberId
  let participationId
  let cameraGeneration = 0
  let retryTimer
  let expiryTimer
  let disconnectedAt = null
  let wantsCamera = false

  function streamFor(member, ownSeat) {
    return ownSeat ? localStream.value : remoteStreams.value[member]
  }

  function send(message) {
    if (socket?.readyState === WebSocket.OPEN) socket.send(JSON.stringify(message))
  }

  function closePeer(id) {
    const peer = peers.get(id)
    if (!peer) return
    peers.delete(id)
    peer.connection.close()
    const streams = { ...remoteStreams.value }
    delete streams[id]
    remoteStreams.value = streams
  }

  function clearMedia() {
    cameraGeneration++
    stopTracks(localStream.value)
    localStream.value = null
    for (const id of peers.keys()) closePeer(id)
  }

  function stopCamera() {
    wantsCamera = false
    send({ type: 'camera', enabled: false })
    clearMedia()
  }

  function disconnect() {
    const previous = socket
    socket = undefined
    memberId = undefined
    participationId = undefined
    roomId.value = null
    connectionState.value = 'idle'
    error.value = ''
    clearTimeout(retryTimer)
    clearTimeout(expiryTimer)
    disconnectedAt = null
    wantsCamera = false
    clearMedia()
    previous?.close()
  }

  function relay(id, payload) {
    send({ type: 'signal', to: id, payload })
  }

  function getPeer(id) {
    const existing = peers.get(id)
    if (existing) return existing
    const connection = new RTCPeerConnection({ iceServers })
    const peer = { connection, pendingIce: [], received: Promise.resolve() }
    peers.set(id, peer)
    for (const track of localStream.value.getVideoTracks()) {
      connection.addTrack(track, localStream.value)
    }
    connection.onicecandidate = ({ candidate }) => {
      if (candidate && peers.get(id) === peer) relay(id, { candidate: candidate.toJSON() })
    }
    connection.ontrack = ({ streams, track }) => {
      if (peers.get(id) !== peer) return
      remoteStreams.value = { ...remoteStreams.value, [id]: streams[0] ?? new MediaStream([track]) }
    }
    connection.onconnectionstatechange = () => {
      if (peers.get(id) === peer && connection.connectionState === 'failed') closePeer(id)
    }
    return peer
  }

  async function offer(id, peer) {
    const { connection } = peer
    try {
      await connection.setLocalDescription(await connection.createOffer())
      if (peers.get(id) === peer) relay(id, { description: connection.localDescription.toJSON() })
    } catch {
      if (peers.get(id) === peer) closePeer(id)
    }
  }

  function updatePeers(members) {
    const others = new Set(members.filter((id) => id !== memberId))
    for (const id of peers.keys()) if (!others.has(id)) closePeer(id)
    if (!localStream.value || !memberId) return
    for (const id of others) {
      if (!peers.has(id) && memberId < id) offer(id, getPeer(id))
    }
  }

  function receiveSignal(id, payload) {
    if (!localStream.value || id === memberId) return
    const peer = getPeer(id)
    const { connection } = peer
    peer.received = peer.received
      .then(async () => {
        if (peers.get(id) !== peer) return
        if (payload.description) {
          await connection.setRemoteDescription(payload.description)
          for (const candidate of peer.pendingIce.splice(0))
            await connection.addIceCandidate(candidate)
          if (payload.description.type === 'offer') {
            await connection.setLocalDescription(await connection.createAnswer())
            if (peers.get(id) === peer)
              relay(id, { description: connection.localDescription.toJSON() })
          }
        } else if (connection.remoteDescription) {
          await connection.addIceCandidate(payload.candidate)
        } else {
          peer.pendingIce.push(payload.candidate)
        }
      })
      .catch(() => {
        if (peers.get(id) === peer) closePeer(id)
      })
  }

  async function startCamera(current) {
    const generation = ++cameraGeneration
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
      if (
        generation !== cameraGeneration ||
        socket !== current ||
        current.readyState !== WebSocket.OPEN ||
        !wantsCamera
      ) {
        stopTracks(stream)
        return
      }
      localStream.value = stream
      for (const track of stream.getVideoTracks()) {
        track.addEventListener('ended', () => {
          if (localStream.value === stream) stopCamera()
        })
      }
      send({ type: 'camera', enabled: true })
    } catch {
      if (socket === current && generation === cameraGeneration) {
        wantsCamera = false
        error.value = '카메라를 사용할 수 없어요. 영물 자리로 수련을 계속할 수 있어요.'
      }
    }
  }

  function connect(entry) {
    if (
      participationId === entry.participationId &&
      socket &&
      connectionState.value === 'connected'
    ) {
      if (!entry.videoAgreed && wantsCamera) stopCamera()
      if (entry.videoAgreed && !wantsCamera) {
        wantsCamera = true
        error.value = ''
        startCamera(socket)
      }
      return
    }
    disconnect()
    if (!entry.participationId) return
    roomId.value = entry.roomId
    participationId = entry.participationId
    wantsCamera = entry.videoAgreed
    openSocket(entry)
  }

  function openSocket(entry) {
    connectionState.value = disconnectedAt === null ? 'connecting' : 'reconnecting'
    const current = new WebSocket(socketAddress(entry.roomId, entry.participationId))
    socket = current
    current.onmessage = ({ data }) => {
      if (socket !== current) return
      const message = JSON.parse(data)
      if (message.type === 'hello') {
        memberId = message.memberId
        connectionState.value = 'connected'
        clearTimeout(expiryTimer)
        disconnectedAt = null
        if (wantsCamera) startCamera(current)
      } else if (message.type === 'peers') {
        updatePeers(message.members)
        rosterRevision.value++
      } else if (message.type === 'signal') {
        receiveSignal(message.from, message.payload)
      } else if (message.type === 'error' && message.code === 'CAMERA_REQUIRED') {
        stopCamera()
        error.value = '영상 공유 동의를 다시 확인해 주세요.'
      }
    }
    current.onclose = ({ reason }) => {
      if (socket !== current) return
      clearMedia()
      if (reason === 'replaced') {
        clearTimeout(expiryTimer)
        connectionState.value = 'replaced'
        return
      }
      if (disconnectedAt === null) {
        disconnectedAt = Date.now()
        expiryTimer = setTimeout(expireConnection, reconnectWindow)
      }
      const remaining = reconnectWindow - (Date.now() - disconnectedAt)
      if (remaining <= 0) {
        expireConnection()
        return
      }
      connectionState.value = 'reconnecting'
      retryTimer = setTimeout(
        () => {
          if (socket !== current) return
          if (Date.now() - disconnectedAt >= reconnectWindow) expireConnection()
          else openSocket(entry)
        },
        Math.min(2500, remaining),
      )
    }
  }

  function expireConnection() {
    const previous = socket
    socket = undefined
    clearTimeout(retryTimer)
    clearTimeout(expiryTimer)
    previous?.close()
    connectionState.value = 'expired'
  }

  return {
    roomId,
    localStream,
    error,
    rosterRevision,
    connectionState,
    connect,
    disconnect,
    stopCamera,
    streamFor,
  }
})
