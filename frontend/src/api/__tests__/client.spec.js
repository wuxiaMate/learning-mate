import { afterEach, describe, expect, it, vi } from 'vitest'
import { handleResponseError, onUnauthorized } from '../client'

// axios 오류 모양: 요청 정보(config.url)와 응답(response.status)
const apiError = (url, status) => ({ config: { url }, response: status ? { status } : undefined })

describe('handleResponseError', () => {
  const handler = vi.fn()
  onUnauthorized(handler)

  afterEach(() => handler.mockClear())

  it('로그인이 필요한 API의 401이면 처리 함수 실행', async () => {
    await expect(handleResponseError(apiError('/plans', 401))).rejects.toBeTruthy()
    expect(handler).toHaveBeenCalledOnce()
  })

  it('로그인 전 API의 401은 무시 (화면에서 직접 안내)', async () => {
    await expect(
      handleResponseError(apiError('/auth/oauth/kakao/callback', 401)),
    ).rejects.toBeTruthy()
    await expect(handleResponseError(apiError('/auth/me', 401))).rejects.toBeTruthy()
    await expect(handleResponseError(apiError('/dev/login', 401))).rejects.toBeTruthy()
    expect(handler).not.toHaveBeenCalled()
  })

  it('401이 아니거나 응답이 없으면 무시', async () => {
    await expect(handleResponseError(apiError('/plans', 500))).rejects.toBeTruthy()
    await expect(handleResponseError(apiError('/plans'))).rejects.toBeTruthy()
    expect(handler).not.toHaveBeenCalled()
  })

  it('오류는 항상 그대로 다시 던짐 (화면의 catch 실행)', async () => {
    const error = apiError('/plans', 401)
    await expect(handleResponseError(error)).rejects.toBe(error)
  })
})
