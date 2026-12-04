import { describe, expect, it } from 'vitest'
import { errorCode, errorMessage, NETWORK_ERROR, RETRY_MESSAGE } from '../errors'

// axios 오류 모양: 응답이 있으면 error.response, 없으면 response 없음
const serverError = (status, code, message = '서버 문구') => ({
  response: { status, data: { success: false, data: null, error: { code, message } } },
})
const networkError = () => Object.assign(new Error('Network Error'), { code: 'ERR_NETWORK' })

describe('errorCode', () => {
  it('서버 응답의 error.code 반환', () => {
    expect(errorCode(serverError(409, 'NICKNAME_TAKEN'))).toBe('NICKNAME_TAKEN')
  })

  it('응답이 없으면 NETWORK_ERROR', () => {
    expect(errorCode(networkError())).toBe(NETWORK_ERROR)
  })

  it('공통 형식이 아닌 응답이면 null', () => {
    expect(errorCode({ response: { status: 502, data: '<html>Bad Gateway</html>' } })).toBeNull()
  })
})

describe('errorMessage', () => {
  it('서버 message 대신 code로 고른 문구 사용', () => {
    expect(errorMessage(serverError(409, 'NICKNAME_TAKEN', 'server says hi'))).toBe(
      '이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요.',
    )
  })

  it('네트워크 오류와 500은 재시도 문구', () => {
    expect(errorMessage(networkError())).toBe(RETRY_MESSAGE)
    expect(errorMessage(serverError(500, 'INTERNAL_ERROR'))).toBe(RETRY_MESSAGE)
  })

  it('모르는 코드·형식이 아닌 응답은 재시도 문구', () => {
    expect(errorMessage(serverError(400, 'SOMETHING_NEW'))).toBe(RETRY_MESSAGE)
    expect(errorMessage({ response: { status: 502, data: '' } })).toBe(RETRY_MESSAGE)
  })

  it('fallback을 주면 네트워크 오류·모르는 코드에 그 문구 사용', () => {
    expect(errorMessage(networkError(), '백엔드를 확인해 주세요.')).toBe('백엔드를 확인해 주세요.')
    expect(errorMessage(serverError(400, 'SOMETHING_NEW'), '백엔드를 확인해 주세요.')).toBe(
      '백엔드를 확인해 주세요.',
    )
  })

  it('fallback이 있어도 아는 코드는 그 코드의 문구', () => {
    expect(errorMessage(serverError(404, 'USER_NOT_FOUND'), '백엔드를 확인해 주세요.')).toBe(
      '사용자를 찾을 수 없어요.',
    )
  })
})
