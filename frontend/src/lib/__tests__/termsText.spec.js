import { describe, expect, it } from 'vitest'
import { formatTermsDate, parseTerms } from '../termsText'

describe('parseTerms', () => {
  it('제목·문단·목록으로 나누고, 이어진 목록 줄은 하나로 묶어요', () => {
    const content = '머리말\r\n\r\n# 제1조 (목적)\n본문 문단\n\n- 하나\n- 둘\n\n- 새 목록\n끝 문단'
    expect(parseTerms(content)).toEqual([
      { type: 'paragraph', text: '머리말' },
      { type: 'heading', text: '제1조 (목적)' },
      { type: 'paragraph', text: '본문 문단' },
      { type: 'list', items: ['하나', '둘'] },
      { type: 'list', items: ['새 목록'] },
      { type: 'paragraph', text: '끝 문단' },
    ])
  })

  it('HTML 태그도 글자 그대로 둬요', () => {
    expect(parseTerms('<img src=x onerror=alert(1)>')).toEqual([
      { type: 'paragraph', text: '<img src=x onerror=alert(1)>' },
    ])
  })

  it('본문이 없으면 빈 목록이에요', () => {
    expect(parseTerms('')).toEqual([])
    expect(parseTerms(undefined)).toEqual([])
  })
})

describe('formatTermsDate', () => {
  it('시행일 버전을 읽기 쉬운 날짜로 바꿔요', () => {
    expect(formatTermsDate('2026-12-07')).toBe('2026. 12. 7.')
    expect(formatTermsDate('v2')).toBe('v2')
  })
})
