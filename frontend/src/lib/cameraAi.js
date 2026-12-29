const FRAME_INTERVAL_MS = 500
const FRAME_SHORT_SIDE = 480
const REPLY_TIMEOUT_MS = 15_000
const RETRY_MS = 5000

function socketAddress() {
  const url = new URL('/camera-ai', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return url
}

/**
 * 수련 카메라 화면을 AI 판정 서버로 보내고 결과를 돌려줘요. (tools/phone-use/session_worker.py)
 * - isActive가 true인 동안만 0.5초 간격으로 전송. 앞 장의 답이 늦으면 답을 받은 직후 다음 장 전송
 * - 사진은 짧은 변을 480으로 축소, 카메라 화면이 더 작으면 원래 크기 유지
 * - 15초 동안 답이 없으면 연결을 닫고 다시 연결
 * - onStatus: checking(자리 확인 전) → on(판정 중), 연결이 안 되면 failed로 알리고 다시 연결해요.
 *   자리 확인 전에 화면이 어둡거나 가려져 있으면 checking과 함께 이유(LOW_LIGHT, OCCLUDED, OTHER) 전달
 * - onJudgment: { presence, reason, attention, notice }. reason은 presence가 UNKNOWN일 때만 포함.
 *   notice: 곧 시간을 멈출 상태를 인지했을 때의 { reason, seconds(기준 시간), remaining(남은 시간) }, 없으면 null.
 *   awaySeconds: presence가 NOT_VISIBLE일 때 자리를 비운 시간(초) 연결 직후 자리 확인 전의 답은 넘기지 않아요.
 * @returns {() => void} 전송을 끝내는 함수
 */
export function createCameraJudge(stream, isActive, onStatus, onJudgment) {
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.srcObject = stream
  const canvas = document.createElement('canvas')
  const context = canvas.getContext('2d', { alpha: false })
  let socket
  let retryTimer
  let frameTimer
  let frameAt = 0
  let stopped = false

  function connect() {
    let confirmed = false
    socket = new WebSocket(socketAddress())
    socket.onopen = () => {
      if (stopped) return
      onStatus('checking')
      frameAt = performance.now()
      sendFrame()
    }
    socket.onmessage = ({ data }) => {
      if (stopped) return
      clearTimeout(frameTimer)
      const now = performance.now()
      frameAt = Math.max(frameAt + FRAME_INTERVAL_MS, now)
      frameTimer = setTimeout(sendFrame, frameAt - now)
      const judgment = JSON.parse(data)
      if (!confirmed) {
        if (judgment.presence === 'UNKNOWN') {
          onStatus('checking', judgment.reason)
          return
        }
        confirmed = true
        onStatus('on')
      }
      onJudgment(judgment)
    }
    socket.onclose = () => {
      clearTimeout(frameTimer)
      if (stopped) return
      onStatus('failed')
      retryTimer = setTimeout(connect, RETRY_MS)
    }
  }

  function sendFrame() {
    if (socket.readyState !== WebSocket.OPEN) return
    if (!isActive() || !video.videoWidth || video.readyState < 2) {
      frameAt = performance.now() + FRAME_INTERVAL_MS
      frameTimer = setTimeout(sendFrame, FRAME_INTERVAL_MS)
      return
    }
    const { videoWidth, videoHeight } = video
    const scale = Math.min(1, FRAME_SHORT_SIDE / Math.min(videoWidth, videoHeight))
    canvas.width = Math.round(videoWidth * scale)
    canvas.height = Math.round(videoHeight * scale)
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    // toBlob은 브라우저가 한가할 때 변환해 0.7초까지 밀리므로, 수 ms로 끝나는 toDataURL을 써요.
    const jpeg = atob(canvas.toDataURL('image/jpeg', 0.8).split(',')[1])
    socket.send(Uint8Array.from(jpeg, (byte) => byte.charCodeAt(0)))
    frameTimer = setTimeout(() => socket.close(), REPLY_TIMEOUT_MS)
  }

  connect()
  video.play().catch(() => {
    if (!stopped) onStatus('failed')
  })

  return () => {
    stopped = true
    clearTimeout(frameTimer)
    clearTimeout(retryTimer)
    socket.close()
    video.pause()
    video.srcObject = null
  }
}
