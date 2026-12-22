const FRAME_INTERVAL_MS = 200
const FRAME_WIDTH = 640
const REPLY_TIMEOUT_MS = 15_000
const RETRY_MS = 5000

function socketAddress() {
  const url = new URL('/camera-ai', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return url
}

/**
 * 수련 카메라 화면을 AI 판정 서버로 보내고 결과를 돌려줘요. (tools/phone-use/session_worker.py)
 * - isActive가 true인 동안만 초당 5장까지 보내고, 앞 장의 답을 받은 뒤 다음 장을 보내요.
 * - onStatus: checking(자리 확인 전) → on(판정 중), 연결이 안 되면 failed로 알리고 다시 연결해요.
 *   자리 확인 전에 화면이 어둡거나 가려져 있으면 checking과 함께 이유(LOW_LIGHT, OCCLUDED, OTHER) 전달
 * - onJudgment: { presence, reason, usingPhone, attention }. reason은 presence가 UNKNOWN일 때만 포함. 연결 직후 자리 확인 전의 답은 넘기지 않아요.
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
  let sentAt = null
  let stopped = false

  function connect() {
    let confirmed = false
    sentAt = null
    socket = new WebSocket(socketAddress())
    socket.onopen = () => onStatus('checking')
    socket.onmessage = ({ data }) => {
      if (stopped) return
      sentAt = null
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
      if (stopped) return
      onStatus('failed')
      retryTimer = setTimeout(connect, RETRY_MS)
    }
  }

  function sendFrame() {
    if (socket.readyState !== WebSocket.OPEN) return
    if (sentAt !== null) {
      if (performance.now() - sentAt > REPLY_TIMEOUT_MS) socket.close()
      return
    }
    if (!isActive() || !video.videoWidth || video.readyState < 2) return
    canvas.width = FRAME_WIDTH
    canvas.height = Math.round((FRAME_WIDTH * video.videoHeight) / video.videoWidth)
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    // toBlob은 브라우저가 한가할 때 변환해 0.7초까지 밀리므로, 수 ms로 끝나는 toDataURL을 써요.
    const jpeg = atob(canvas.toDataURL('image/jpeg', 0.8).split(',')[1])
    sentAt = performance.now()
    socket.send(Uint8Array.from(jpeg, (byte) => byte.charCodeAt(0)))
  }

  connect()
  const timer = setInterval(sendFrame, FRAME_INTERVAL_MS)
  video.play().catch(() => {
    if (!stopped) onStatus('failed')
  })

  return () => {
    stopped = true
    clearInterval(timer)
    clearTimeout(retryTimer)
    socket.close()
    video.pause()
    video.srcObject = null
  }
}
