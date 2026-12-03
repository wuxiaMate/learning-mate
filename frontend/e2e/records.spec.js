import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('수련록: 월간 달력에서 날짜를 골라 회차를 펼치고 상세로 갔다가 돌아와요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('수련록')
  await expect(dialog.locator('.record-month-label')).toHaveText('2026년 12월')
  await expect(dialog.locator('#record-day-label')).toHaveText('12월 전체')
  await expect(dialog.locator('#record-total')).toHaveText('2시간 54분')
  await expect(dialog.locator('[data-record-month-all]')).toHaveAttribute('aria-pressed', 'true')
  await expect(dialog.locator('.record-day h4')).toHaveText(['12월 2일 (수)', '12월 1일 (화)'])
  await expect(dialog.locator('[data-record-day="2026-12-02"]')).toHaveAttribute(
    'data-has-video',
    '',
  )
  await expect(dialog.locator('[data-record-day="2026-12-01"]')).toHaveAttribute(
    'data-has-record',
    '',
  )
  await expect(dialog.locator('[data-record-day="2026-12-02"]')).toHaveAttribute(
    'aria-current',
    'date',
  )
  await expect(dialog.locator('[data-record-month-step="1"]')).toBeDisabled()

  await dialog.locator('[data-record-day="2026-12-02"]').click()
  await expect(dialog.locator('#record-day-label')).toHaveText('오늘')
  await expect(dialog.locator('#record-total')).toHaveText('1시간 26분')
  await expect(dialog.locator('.record-entry')).toHaveText([
    /09:30\s*DB 기출 풀이 \(38분\)/,
    /11:00\s*자료구조 복습 \(48분\)/,
  ])
  await expect(dialog.locator('.record-video-icon')).toHaveCount(1)

  await dialog.locator('.record-entry', { hasText: 'DB 기출 풀이' }).click()
  const session = dialog.locator('.record-session[open]')
  await expect(session.locator('.record-earned')).toHaveText('내공 +38')
  await session.getByRole('button', { name: '상세히 보기 ›' }).click()

  await expect(panelTitle(page)).toHaveText('수련 상세')
  const body = dialog.locator('.record-detail-body')
  await expect(body.locator('h3')).toHaveText('DB 기출 풀이')
  await expect(body.locator('.record-inspect-meta')).toHaveText(
    /12월 2일 \(수\) 09:30\s*데이터베이스\s*기출\s*정보처리기사\s*AI 카메라/,
  )
  await expect(body.locator('.record-detail-metrics dd')).toHaveText(['38분', '+38'])
  await expect(body.locator('.record-events')).toContainText('저장된 이벤트가 없어요.')
  await expect(body.getByRole('heading', { name: '타임랩스 (예시)' })).toBeVisible()

  await dialog.getByRole('button', { name: '‹ 수련록' }).click()
  await expect(panelTitle(page)).toHaveText('수련록')
  await expect(dialog.locator('#record-day-label')).toHaveText('오늘')
  await expect(dialog.locator('.record-session[open] .record-work strong')).toHaveText(
    'DB 기출 풀이',
  )
  await expect(dialog.getByRole('button', { name: '상세히 보기 ›' })).toBeFocused()
})

test('이전 달은 그 달 전체를 보여 주고, 이번 달 뒤로는 갈 수 없어요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '이전 달' }).click()
  await expect(dialog.locator('.record-month-label')).toHaveText('2026년 11월')
  await expect(dialog.locator('#record-day-label')).toHaveText('11월 전체')
  await expect(dialog.locator('.record-day h4')).toHaveText(['11월 23일 (월)'])
  await expect(dialog.locator('.record-entry')).toHaveText([/14:10\s*데이터베이스 기출 \(52분\)/])
  await dialog.locator('[data-record-day="2026-11-24"]').click()
  await expect(dialog.locator('.journal-empty')).toHaveText('이날 남긴 수련 기록이 없어요.')
  await dialog.getByRole('button', { name: '다음 달' }).click()
  await expect(dialog.locator('.record-month-label')).toHaveText('2026년 12월')
  await expect(dialog.locator('[data-record-month-all]')).toBeFocused()
})

test('회차 기록을 고치고, 타임랩스를 재생한 뒤 영상만 지워요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await dialog.locator('.record-entry', { hasText: 'DB 기출 풀이' }).click()
  await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
  const body = dialog.locator('.record-detail-body')

  await body.getByRole('button', { name: '기록 수정' }).click()
  const form = body.locator('#record-edit-form')
  await expect(form.locator('input[name="name"]')).toBeFocused()
  await expect(form.locator('input[name="tag"]')).toHaveValue('기출')
  await form.locator('input[name="name"]').fill('   ')
  await form.getByRole('button', { name: '저장' }).click()
  expect(
    await form.locator('input[name="name"]').evaluate((input) => input.validationMessage),
  ).toBe('수련 이름을 적어 주세요.')
  await form.locator('input[name="name"]').fill('DB 기출 1회')
  await form.locator('input[name="tag"]').fill('오답 정리')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(body.locator('.record-detail-status')).toHaveText('기록을 저장했어요.')
  await expect(body.locator('h3')).toHaveText('DB 기출 1회')
  await expect(body.locator('.record-inspect-meta')).toContainText('오답 정리')
  await expect(body.getByRole('button', { name: '기록 수정' })).toBeFocused()

  const timelapse = body.locator('.record-timelapse')
  await expect(timelapse.locator('video')).toBeHidden()
  await expect(timelapse.getByRole('link', { name: '다운로드' })).toHaveAttribute(
    'download',
    'DB 기출 1회-타임랩스-예시.mp4',
  )
  await timelapse.getByRole('button', { name: '재생' }).click()
  await expect(timelapse.locator('video')).toBeVisible()
  await expect(timelapse.locator('video')).toHaveAttribute('src', /record-video-example/)

  await timelapse.getByRole('button', { name: '영상 삭제' }).click()
  await expect(timelapse.locator('.record-video-confirm')).toContainText(
    '이 회차의 영상만 지울까요?',
  )
  await timelapse.locator('.record-video-confirm').getByRole('button', { name: '삭제' }).click()
  await expect(body.locator('.record-detail-status')).toHaveText('영상을 삭제했어요.')
  await expect(body.getByRole('heading', { name: '타임랩스 (예시)' })).toHaveCount(0)

  await dialog.getByRole('button', { name: '‹ 수련록' }).click()
  await expect(dialog.locator('.record-video-icon')).toHaveCount(0)
  await expect(dialog.locator('.record-entry').first()).toContainText('DB 기출 1회')
})

test('기록 찾기: 조건으로 걸러 날짜별로 묶고, 날짜를 눌러 회차를 펼쳐요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '기록 찾기')
  const dialog = panel(page)
  const filters = dialog.locator('#record-filters')
  await expect(panelTitle(page)).toHaveText('기록 찾기')
  await expect(filters.locator('select[name="year"]')).toHaveValue('2026')
  await expect(filters.locator('select[name="month"]')).toHaveValue('12')
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (2일)')
  await expect(dialog.locator('#record-total')).toHaveText('2시간 54분')

  await filters.getByLabel('영상이 있는 기록만').check()
  await filters.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (1일)')
  await dialog.locator('[data-record-search-day="2026-12-02"]').click()
  await expect(dialog.locator('[data-record-search-day="2026-12-02"]')).toHaveAttribute(
    'aria-expanded',
    'true',
  )
  await expect(dialog.locator('#record-search-day-results .record-entry')).toHaveText([
    /DB 기출 풀이/,
  ])

  await filters.getByRole('button', { name: '필터 초기화' }).click()
  await expect(filters.getByLabel('영상이 있는 기록만')).not.toBeChecked()
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (2일)')

  await filters.locator('select[name="mode"]').selectOption('camera')
  await filters.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('#record-total')).toHaveText('1시간 21분')
  await filters.locator('select[name="month"]').selectOption('11')
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (0일)')
  await expect(dialog.locator('.journal-empty')).toHaveText('조건에 맞는 수련 기록이 없어요.')
  await filters.locator('select[name="mode"]').selectOption('')
  await filters.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (1일)')

  await dialog.locator('[data-record-search-day="2026-11-23"]').click()
  await dialog.locator('.record-entry', { hasText: '데이터베이스 기출' }).click()
  await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
  await expect(dialog.getByRole('button', { name: '‹ 검색 결과' })).toBeVisible()
  await expect(
    page.locator('#yard-side').getByRole('button', { name: '기록 찾기' }),
  ).toHaveAttribute('aria-current', 'page')
  await dialog.getByRole('button', { name: '‹ 검색 결과' }).click()
  await expect(panelTitle(page)).toHaveText('기록 찾기')
  await expect(filters.locator('select[name="month"]')).toHaveValue('11')
  await expect(dialog.locator('.record-session[open]')).toContainText('데이터베이스 기출')
})
