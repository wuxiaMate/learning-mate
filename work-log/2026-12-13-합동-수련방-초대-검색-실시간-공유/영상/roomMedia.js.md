# roomMedia.js

[원본 파일](../../../frontend/src/stores/roomMedia.js)

상대별 송출 연결과 수신 연결을 분리했다. 카메라를 끌 때 송출 연결만 정리하고 수신 영상은 유지한다.

## 주요 구현

```javascript
import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'
// 기존 구현 생략
export const useRoomMediaStore = defineStore('roomMedia', () => {
  const roomId = ref(null)
  const localStream = shallowRef(null)
  const remoteStreams = shallowRef({})
  const error = ref('')
  const rosterRevision = ref(0)
  const connectionState = ref('idle')
// 수정
  const focusRevision = ref(0)
  const peers = new Map()
  let socket
  let memberId
  let participationId
// 기존 구현 생략
  function closePeer(id) {
    const peer = peers.get(id)
    if (!peer) return
    peers.delete(id)
    peer.connection.close()
    const streams = { ...remoteStreams.value }
// 수정
    if (!peer.receiving) return
    delete streams[peer.member]
    remoteStreams.value = streams
  }

  function clearMedia() {
// 기존 구현 생략

  function stopCamera() {
    wantsCamera = false
    send({ type: 'camera', enabled: false })
// 수정
    cameraGeneration++
    stopTracks(localStream.value)
    localStream.value = null
    for (const [key, peer] of peers) if (!peer.receiving) closePeer(key)
  }

  function disconnect() {
    const previous = socket
    socket = undefined
// 기존 구현 생략
    clearMedia()
    previous?.close()
  }

// 수정
  // 송출·수신을 분리해 내 영상을 꺼도 다른 멤버의 영상은 유지한다.
  function relay(peer, payload) {
    send({ type: 'signal', to: peer.member, receiving: peer.receiving, payload })
  }

// 수정
  function createPeer(member, receiving) {
    const key = (receiving ? 'in:' : 'out:') + member
    const connection = new RTCPeerConnection({ iceServers })
// 수정
    const peer = { key, member, receiving, connection, pendingIce: [], received: Promise.resolve() }
    peers.set(key, peer)
    if (!receiving) {
      for (const track of localStream.value.getVideoTracks()) {
        connection.addTransceiver(track, { direction: 'sendonly', streams: [localStream.value] })
      }
    }
    connection.onicecandidate = ({ candidate }) => {
// 수정
      if (candidate && peers.get(key) === peer) relay(peer, { candidate: candidate.toJSON() })
    }
    connection.ontrack = ({ streams, track }) => {
// 수정
      if (!receiving || peers.get(key) !== peer || track.kind !== 'video') return
      remoteStreams.value = {
        ...remoteStreams.value,
        [member]: streams[0] ?? new MediaStream([track]),
      }
    }
    connection.onconnectionstatechange = () => {
// 수정
      if (peers.get(key) === peer && connection.connectionState === 'failed') {
        closePeer(key)
        error.value = '일부 영상에 연결하지 못했어요. 네트워크를 확인해 주세요.'
      }
    }
    return peer
  }

// 수정
  async function offer(peer) {
    const { connection, key } = peer
    try {
      await connection.setLocalDescription(await connection.createOffer())
// 수정
      if (peers.get(key) === peer)
        relay(peer, { description: connection.localDescription.toJSON() })
    } catch {
// 수정
      if (peers.get(key) === peer) closePeer(key)
    }
  }

// 수정
  function updatePeers(cameras, audience) {
    for (const [key, peer] of peers) {
      if (!(peer.receiving ? cameras : audience).includes(peer.member)) closePeer(key)
    }
    if (!localStream.value || !cameras.includes(memberId)) return
    for (const id of audience) {
      if (id !== memberId && !peers.has('out:' + id)) offer(createPeer(id, false))
    }
  }

// 수정
  function receiveSignal(id, payload, fromViewer) {
    if (id === memberId) return
    const key = (fromViewer ? 'out:' : 'in:') + id
    let peer = peers.get(key)
    if (!peer && fromViewer) return
    if (!peer) peer = createPeer(id, true)
    const { connection } = peer
    peer.received = peer.received
      .then(async () => {
// 수정
        if (peers.get(key) !== peer) return
        if (payload.description) {
          await connection.setRemoteDescription(payload.description)
          for (const candidate of peer.pendingIce.splice(0))
            await connection.addIceCandidate(candidate)
// 수정
          if (!fromViewer) {
            await connection.setLocalDescription(await connection.createAnswer())
// 수정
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
// 수정
        if (peers.get(key) === peer) closePeer(key)
      })
  }

  async function startCamera(current) {
// 기존 구현 생략
  function openSocket(entry) {
    connectionState.value = disconnectedAt === null ? 'connecting' : 'reconnecting'
    const current = new WebSocket(socketAddress(entry.roomId, entry.participationId))
// 기존 구현 생략
        clearTimeout(expiryTimer)
        disconnectedAt = null
        if (wantsCamera) startCamera(current)
      } else if (message.type === 'peers') {
// 수정
        updatePeers(message.members, message.audience ?? message.members)
        rosterRevision.value++
      } else if (message.type === 'signal') {
// 수정
        receiveSignal(message.from, message.payload, message.receiving)
      } else if (message.type === 'focus') {
        focusRevision.value++
      } else if (message.type === 'error' && message.code === 'CAMERA_REQUIRED') {
        stopCamera()
        error.value = '영상 공유 동의를 다시 확인해 주세요.'
      }
// 기존 구현 생략
  function expireConnection() {
    const previous = socket
    socket = undefined
// 기존 구현 생략
    roomId,
    localStream,
    error,
    rosterRevision,
// 수정
    focusRevision,
    connectionState,
    connect,
    disconnect,
    stopCamera,
// 기존 구현 생략
})
```
