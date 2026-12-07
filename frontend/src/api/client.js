import axios from 'axios'

// 모든 API 호출 공용 인스턴스
// - 개발 중에는 Vite proxy가 /api 요청을 http://localhost:8080으로 전달
const client = axios.create({
  baseURL: '/api',
  // 다른 출처 API 호출 시에도 세션 쿠키 전송
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
})

// 401 무시 대상: 로그인 전에 쓰는 API (401이 "로그인 실패" 의미라 화면에서 직접 안내)
// - /auth/me는 라우터 가드가 사유와 함께 처리
// - /terms: 가입 전 약관 조회
const PUBLIC_PATHS = ['/auth/', '/dev/', '/terms']

let unauthorizedHandler = null

// 401 처리 함수 등록 (main.js에서 라우터 이동 연결)
// - client가 router를 직접 import하면 순환 참조 발생 → 바깥에서 주입
export function onUnauthorized(handler) {
  unauthorizedHandler = handler
}

// 응답 오류 공통 처리
// - 로그인이 필요한 API의 401(세션 만료 등) → 등록된 처리 함수 실행
// - 오류는 항상 그대로 다시 던짐 → 호출한 화면의 catch도 실행됨
export function handleResponseError(error) {
  const url = error.config?.url ?? ''
  const isPublic = PUBLIC_PATHS.some((path) => url.startsWith(path))
  if (error.response?.status === 401 && !isPublic) {
    unauthorizedHandler?.()
  }
  return Promise.reject(error)
}

client.interceptors.response.use((response) => response, handleResponseError)

export default client
