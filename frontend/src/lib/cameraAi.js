const FRAME_INTERVAL_MS = 500
const MAX_INTERVAL_MS = 2000
const FRAME_SHORT_SIDE = 480
const REPLY_TIMEOUT_MS = 15_000
const RETRY_MS = 5000
const POLL_MS = 500
const REST_AFTER_MS = 60_000
const REPLACED_CODE = 4001

function socketAddress() {
  const url = new URL('/camera-ai', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return url
}

/** 서버가 알려 준 다음 사진까지의 간격(밀리초). 값이 없거나 이상하면 기본 간격 */
function nextInterval({ nextSeconds }) {
  const interval = nextSeconds * 1000
  return interval >= FRAME_INTERVAL_MS && interval <= MAX_INTERVAL_MS ? interval : FRAME_INTERVAL_MS
}

/**
 * 수련 카메라 화면을 AI 판정 서버로 보내고 결과 전달 (tools/phone-use/session_worker.py)
 * 1. isActive가 true인 동안만 연결하고 전송. 60초 넘게 멈춰 있으면 연결을 끊어 자리를 비우고, 다시 활성화되면 연결
 * 2. 서버가 답마다 알려 주는 간격(평소 0.5초, 붐비면 최대 2초)으로 전송. 답이 늦으면 받은 직후 다음 장 전송
 * 3. 사진은 짧은 변을 480으로 축소, 카메라 화면이 더 작으면 원래 크기 유지
 * 4. 연결이 끊기거나 15초 동안 답이 없으면 5초 뒤 다시 연결
 * - onStatus: 연결 상태
 *   - checking: 자리 확인 전. 화면이 어둡거나 가려져 있으면 이유(LOW_LIGHT, OCCLUDED, OTHER) 함께 전달
 *   - on: 판정 중
 *   - waiting: 서버 자리가 모두 차 차례를 기다리는 중. 자리가 나면 자동으로 시작
 *   - failed: 연결 실패
 *   - replaced: 같은 회원이 다른 화면에서 카메라를 사용 중. 멈췄다가 다시 활성화하면 연결
 * - onJudgment: { presence, reason, attention, notice }. reason은 presence가 UNKNOWN일 때만 포함.
 *   notice: 곧 시간을 멈출 상태를 인지했을 때의 { reason, seconds(기준 시간), remaining(남은 시간) }, 없으면 null.
 *   awaySeconds: presence가 NOT_VISIBLE일 때 자리를 비운 시간(초). 연결 직후 자리 확인 전의 답은 전달하지 않음
 * @returns {() => void} 전송을 끝내는 함수
 */
export function createCameraJudge(stream, isActive, onStatus, onJudgment) {
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.srcObject = stream
  const canvas = document.createElement('canvas')
  const context = canvas.getContext('2d', { alpha: false })
  let socket = null
  let runTimer
  let replyTimer
  let frameAt = 0
  let pausedAt = null
  let replaced = false
  let stopped = false

  function schedule(delay) {
    clearTimeout(runTimer)
    runTimer = setTimeout(run, delay)
  }

  /**
   * 지금 할 일 하나를 고르는 반복 동작
   * 1. 멈춰 있으면 0.5초마다 다시 확인하고, 60초가 지나면 연결 종료
   * 2. 다른 화면에서 사용 중이면 멈췄다가 다시 활성화될 때까지 연결하지 않음
   * 3. 연결이 없으면 연결, 있으면 사진 한 장 전송
   */
  function run() {
    const now = performance.now()
    if (!isActive() || !video.videoWidth || video.readyState < 2) {
      pausedAt ??= now
      replaced = false
      frameAt = now + POLL_MS
      if (now - pausedAt >= REST_AFTER_MS) disconnect()
      schedule(POLL_MS)
    } else if (replaced) {
      schedule(POLL_MS)
    } else {
      pausedAt = null
      if (!socket) connect()
      else if (socket.readyState === WebSocket.OPEN) sendFrame()
    }
  }

  /**
   * 판정 서버에 연결하고 답 처리
   * 1. 차례를 기다리라는 답이면 waiting 안내 후 다음 답까지 대기
   * 2. 자리를 확인하기 전의 UNKNOWN은 checking으로만 안내
   * 3. 그 밖의 답은 onJudgment로 전달하고 다음 전송 예약
   */
  function connect() {
    const current = new WebSocket(socketAddress())
    let confirmed = false
    socket = current
    replyTimer = setTimeout(lose, REPLY_TIMEOUT_MS)
    current.onopen = () => {
      if (socket !== current) return
      clearTimeout(replyTimer)
      onStatus('checking')
      frameAt = performance.now()
      run()
    }
    current.onmessage = ({ data }) => {
      if (socket !== current) return
      clearTimeout(replyTimer)
      const judgment = JSON.parse(data)
      if (judgment.waiting) {
        onStatus('waiting')
        return
      }
      const now = performance.now()
      frameAt = Math.max(frameAt + nextInterval(judgment), now)
      schedule(frameAt - now)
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
    current.onclose = ({ code }) => {
      if (socket !== current) return
      if (code === REPLACED_CODE) {
        disconnect()
        replaced = true
        onStatus('replaced')
        schedule(POLL_MS)
      } else lose()
    }
  }

  function sendFrame() {
    const { videoWidth, videoHeight } = video
    const scale = Math.min(1, FRAME_SHORT_SIDE / Math.min(videoWidth, videoHeight))
    canvas.width = Math.round(videoWidth * scale)
    canvas.height = Math.round(videoHeight * scale)
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    // toBlob은 브라우저가 한가할 때 변환해 0.7초까지 밀리므로, 수 ms로 끝나는 toDataURL을 써요.
    const jpeg = atob(canvas.toDataURL('image/jpeg', 0.8).split(',')[1])
    socket.send(Uint8Array.from(jpeg, (byte) => byte.charCodeAt(0)))
    replyTimer = setTimeout(lose, REPLY_TIMEOUT_MS)
  }

  /** 연결을 잃었음을 알리고 5초 뒤 다시 연결 */
  function lose() {
    disconnect()
    onStatus('failed')
    schedule(RETRY_MS)
  }

  /** 지금 연결을 버림. 늦게 도착한 답과 종료 알림은 무시 */
  function disconnect() {
    clearTimeout(replyTimer)
    const old = socket
    socket = null
    old?.close()
  }

  video.play().catch(() => {
    if (!stopped) onStatus('failed')
  })
  run()

  return () => {
    stopped = true
    clearTimeout(runTimer)
    disconnect()
    video.pause()
    video.srcObject = null
  }
}
