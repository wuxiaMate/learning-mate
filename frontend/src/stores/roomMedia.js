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
  const focusRevision = ref(0)
  const analysis = shallowRef(null)
  const peers = new Map()
  let socket
  let mediaRoom
  let mediaConnection
  let mediaGrant
  let cameraPublication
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
    if (!peer.receiving) return
    delete streams[peer.member]
    remoteStreams.value = streams
  }

  function clearMedia() {
    cameraGeneration++
    analysis.value = null
    cameraPublication = undefined
    const previousRoom = mediaRoom
    mediaRoom = undefined
    mediaConnection = undefined
    mediaGrant = undefined
    if (previousRoom) void previousRoom.disconnect().catch(() => {})
    stopTracks(localStream.value)
    localStream.value = null
    for (const id of peers.keys()) closePeer(id)
    remoteStreams.value = {}
  }

  function stopCamera() {
    wantsCamera = false
    send({ type: 'camera', enabled: false })
    cameraGeneration++
    analysis.value = null
    if (cameraPublication?.track && mediaRoom) {
      void mediaRoom.localParticipant.unpublishTrack(cameraPublication.track).catch(() => {})
    }
    cameraPublication = undefined
    stopTracks(localStream.value)
    localStream.value = null
    for (const [key, peer] of peers) if (!peer.receiving) closePeer(key)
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

  // 송출·수신을 분리해 내 영상을 꺼도 다른 멤버의 영상은 유지한다.
  function relay(peer, payload) {
    send({ type: 'signal', to: peer.member, receiving: peer.receiving, payload })
  }

  function createPeer(member, receiving) {
    const key = (receiving ? 'in:' : 'out:') + member
    const connection = new RTCPeerConnection({ iceServers })
    const peer = { key, member, receiving, connection, pendingIce: [], received: Promise.resolve() }
    peers.set(key, peer)
    if (!receiving) {
      for (const track of localStream.value.getVideoTracks()) {
        connection.addTransceiver(track, { direction: 'sendonly', streams: [localStream.value] })
      }
    }
    connection.onicecandidate = ({ candidate }) => {
      if (candidate && peers.get(key) === peer) relay(peer, { candidate: candidate.toJSON() })
    }
    connection.ontrack = ({ streams, track }) => {
      if (!receiving || peers.get(key) !== peer || track.kind !== 'video') return
      remoteStreams.value = {
        ...remoteStreams.value,
        [member]: streams[0] ?? new MediaStream([track]),
      }
    }
    connection.onconnectionstatechange = () => {
      if (peers.get(key) === peer && connection.connectionState === 'failed') {
        closePeer(key)
        error.value = '일부 영상에 연결하지 못했어요. 네트워크를 확인해 주세요.'
      }
    }
    return peer
  }

  async function offer(peer) {
    const { connection, key } = peer
    try {
      await connection.setLocalDescription(await connection.createOffer())
      if (peers.get(key) === peer)
        relay(peer, { description: connection.localDescription.toJSON() })
    } catch {
      if (peers.get(key) === peer) closePeer(key)
    }
  }

  function updatePeers(cameras, audience) {
    for (const [key, peer] of peers) {
      if (!(peer.receiving ? cameras : audience).includes(peer.member)) closePeer(key)
    }
    if (!localStream.value || !cameras.includes(memberId)) return
    for (const id of audience) {
      if (id !== memberId && !peers.has('out:' + id)) offer(createPeer(id, false))
    }
  }

  async function openMedia(current, credentials) {
    const { Room, RoomEvent, Track } = await import('livekit-client')
    // SDK를 불러오는 사이 나갔거나 방을 바꾼 경우 기존 접속 요청을 버린다.
    if (socket !== current || mediaGrant !== credentials) return
    const room = new Room()
    mediaRoom = room
    room.on(RoomEvent.TrackSubscribed, (track, publication, participant) => {
      if (mediaRoom !== room || track.kind !== Track.Kind.Video) return
      const [id] = participant.identity.split(':')
      remoteStreams.value = {
        ...remoteStreams.value,
        [id]: new MediaStream([track.mediaStreamTrack]),
      }
    })
    room.on(RoomEvent.TrackUnsubscribed, (track, publication, participant) => {
      const [id] = participant.identity.split(':')
      if (mediaRoom !== room || !remoteStreams.value[id]?.getTracks().includes(track.mediaStreamTrack)) return
      const streams = { ...remoteStreams.value }
      delete streams[id]
      remoteStreams.value = streams
    })
    room.on(RoomEvent.Disconnected, () => {
      if (mediaRoom !== room) return
      stopCamera()
      remoteStreams.value = {}
      error.value = '영상 서버 연결이 끊겼어요. 다시 입장하면 영상에 연결할 수 있어요.'
    })
    await room.connect(credentials.url, credentials.token)
    return { room, Track }
  }

  function receiveSignal(id, payload, fromViewer) {
    if (id === memberId) return
    const key = (fromViewer ? 'out:' : 'in:') + id
    let peer = peers.get(key)
    if (!peer && fromViewer) return
    if (!peer) peer = createPeer(id, true)
    const { connection } = peer
    peer.received = peer.received
      .then(async () => {
        if (peers.get(key) !== peer) return
        if (payload.description) {
          await connection.setRemoteDescription(payload.description)
          for (const candidate of peer.pendingIce.splice(0))
            await connection.addIceCandidate(candidate)
          if (!fromViewer) {
            await connection.setLocalDescription(await connection.createAnswer())
            if (peers.get(key) === peer)
              relay(peer, { description: connection.localDescription.toJSON() })
          }
        } else if (connection.remoteDescription) {
          await connection.addIceCandidate(payload.candidate)
        } else {
          peer.pendingIce.push(payload.candidate)
        }
      })
      .catch(() => {
        if (peers.get(key) === peer) closePeer(key)
      })
  }

  async function startCamera(current) {
    const generation = ++cameraGeneration
    const connection = mediaConnection
    let stream
    try {
      const media = await connection
      if (connection && !media) return
      if (socket !== current || generation !== cameraGeneration || !wantsCamera) return
      stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
      if (
        generation !== cameraGeneration ||
        socket !== current ||
        current.readyState !== WebSocket.OPEN ||
        !wantsCamera
      ) {
        stopTracks(stream)
        return
      }
      if (media) {
        // 미리보기에 쓰는 카메라의 영상 트랙 하나를 LiveKit에도 발행한다.
        const [track] = stream.getVideoTracks()
        const publication = await media.room.localParticipant.publishTrack(track, {
          source: media.Track.Source.Camera,
          videoCodec: 'h264',
        })
        if (socket !== current || generation !== cameraGeneration || !wantsCamera) {
          if (publication.track) await media.room.localParticipant.unpublishTrack(publication.track)
          stopTracks(stream)
          return
        }
        cameraPublication = publication
      }
      localStream.value = stream
      for (const track of stream.getVideoTracks()) {
        track.addEventListener('ended', () => {
          if (localStream.value === stream) stopCamera()
        })
      }
      // Spring이 현재 트랙의 판정과 녹화를 연결할 수 있도록 SID를 알린다.
      send({ type: 'camera', enabled: true, trackSid: cameraPublication?.trackSid })
    } catch {
      stopTracks(stream)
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
      connectionState.value === 'connected' &&
      !(entry.videoAgreed && mediaGrant && !mediaGrant.canPublish)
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
        if (message.media) {
          mediaGrant = message.media
          mediaConnection = openMedia(current, mediaGrant).catch(() => {
            if (socket === current && mediaGrant === message.media) {
              wantsCamera = false
              error.value = '영상 서버에 연결하지 못했어요. 영물 자리로 수련을 계속할 수 있어요.'
            }
          })
        }
        if (wantsCamera) startCamera(current)
      } else if (message.type === 'peers') {
        if (!mediaGrant) updatePeers(message.members, message.audience ?? message.members)
        rosterRevision.value++
      } else if (message.type === 'signal' && !mediaGrant) {
        receiveSignal(message.from, message.payload, message.receiving)
      } else if (message.type === 'analysis' && localStream.value) {
        analysis.value = message
      } else if (message.type === 'focus') {
        focusRevision.value++
      } else if (message.type === 'error' && message.code === 'CAMERA_REQUIRED') {
        if (mediaGrant) mediaGrant.canPublish = false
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
    analysis,
    error,
    rosterRevision,
    focusRevision,
    connectionState,
    connect,
    disconnect,
    stopCamera,
    streamFor,
  }
})
