const RETRY_MIN_MS = 3000
const RETRY_MAX_MS = 30_000

/**
 * 앱 접속 상태 유지
 * 1. 로그인한 동안 접속 확인용 소켓을 열어 두고, 끊기면 간격을 늘려 다시 연결
 * 2. 같은 수련방 멤버에게 접속 중인지 여부만 알림
 * @returns {() => void} 접속을 끝내는 함수
 */
export function keepAppPresence() {
  let socket
  let timer
  let delay = RETRY_MIN_MS
  let stopped = false

  function open() {
    const url = new URL('/api/app-socket', window.location.href)
    url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
    socket = new WebSocket(url)
    socket.onopen = () => {
      delay = RETRY_MIN_MS
    }
    socket.onclose = () => {
      if (stopped) return
      timer = setTimeout(open, delay)
      delay = Math.min(delay * 2, RETRY_MAX_MS)
    }
  }

  open()
  return () => {
    stopped = true
    clearTimeout(timer)
    socket.close()
  }
}
