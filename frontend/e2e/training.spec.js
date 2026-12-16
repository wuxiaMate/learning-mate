import { expect, test } from '@playwright/test'
import {
  enterYard,
  openFromNav,
  panel,
  panelTitle,
  selectSubject,
  startTraining,
} from './support.js'

/**
 * 1. 수련 중 연무장에 돌아와도 오늘 순공은 서버의 확정 시간 유지
 * 2. 로컬 출관 상세를 확인한 뒤에도 서버 응답이 바뀌기 전에는 확정 시간 유지
 */
test('폐관 수련: 보상 안내 → 수련 환경 → 카메라 배치 → 수련 → 연무장 → 복구 → 목표 달성 → 출관 → 상세', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  const dialog = panel(page)
  const yard = page.locator('main.yard')
  const actions = page.locator('.training-actions')

  await actions.getByRole('button', { name: '폐관 수련' }).click()
  await expect(panelTitle(page)).toHaveText('폐관 수련')
  await expect(dialog.getByRole('heading', { name: '수련 보상' })).toBeFocused()
  await expect(dialog.locator('[data-setup-seclusion]')).toHaveText(
    '집중 시간을 정하고 수련해요. 정한 시간 대비 순공이 70% 미만이면 내공을 0.5배만 받아요. 목표를 채우면 내공을 1.2배 받아요.',
  )
  await expect(dialog.locator('[data-setup-breathing]')).toBeHidden()
  await expect(dialog.getByRole('button', { name: '이전' })).toBeHidden()

  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('heading', { name: '수련 환경' })).toBeFocused()
  const next = dialog.getByRole('button', { name: '다음' })
  await expect(next).toBeDisabled()
  await expect(dialog.locator('.prepare-camera-hint')).toHaveText(
    '카메라가 연결되면 다음 단계로 갈 수 있어요.',
  )
  await expect(dialog.locator('.prepare-places label')).toHaveText([
    /폐관 동굴/,
    /은거 석실/,
    /폭포 석굴/,
  ])
  await expect(dialog.getByLabel('폐관 동굴')).toBeChecked()
  await expect(dialog.locator('select[name="skyTime"]')).toBeHidden()
  await expect(dialog.getByLabel('일주향 표시')).toBeChecked()
  await expect(dialog.locator('#minutes')).toHaveValue('50')

  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.locator('video[aria-label="카메라 미리보기"]')).toBeVisible()
  await expect(next).toBeEnabled()
  await expect(dialog.locator('.prepare-camera-hint')).toBeHidden()
  await expect(dialog.locator('select[name="camera"]')).toBeEnabled()

  await dialog.getByLabel('폭포 석굴').check()
  await dialog.locator('select[name="sound"]').selectOption('없음')
  await expect(dialog.locator('#prepare-volume')).toBeDisabled()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '25분' }).click()
  await expect(dialog.locator('#minutes')).toHaveValue('25')
  await expect(dialog.getByRole('button', { name: '25분' })).toHaveAttribute('aria-pressed', 'true')

  await next.click()
  await expect(dialog.getByRole('heading', { name: '카메라 배치 방법' })).toBeFocused()
  await expect(dialog.locator('.prepare-guide figcaption')).toHaveCount(4)
  await expect(dialog.locator('#prepare-camera-required')).toBeHidden()
  await dialog.getByRole('button', { name: '시작' }).click()

  await expect(yard).toHaveClass(/focus-mode/)
  expect(api.subjects).toEqual([expect.objectContaining({ name: '알고리즘' })])
  expect(api.calls.find(({ type }) => type === 'start-session').body).toMatchObject({
    kind: 'SECLUSION',
    placeCode: 'WATERFALL',
    targetSeconds: 1500,
    clientPlatform: 'PC_WEB',
    clientAppVersion: expect.any(String),
  })
  await expect(yard).toHaveAttribute('aria-label', '폐관 수련')
  await expect(page.locator('[data-static-place="waterfall"]')).toBeVisible()
  await expect(page.locator('.yard-top')).toBeHidden()
  await expect(actions).toBeHidden()
  const bar = page.locator('.session-bar')
  await expect(bar).toHaveAttribute('aria-label', '진행 중인 폐관 수련')
  await expect(bar.locator('#elapsed')).toHaveText('00:00')
  await expect(bar.locator('#session-target')).toHaveText('25:00')
  await expect(bar.locator('#session-task')).toBeHidden()
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeFocused()
  await expect(bar.getByRole('button', { name: '연무장' })).toBeHidden()

  await page.clock.fastForward('10:00')
  await expect(bar.locator('#elapsed')).toHaveText('10:00')
  await expect(bar.locator('#session-progress')).toHaveAttribute('value', String(10 * 60000))
  await yard.focus()
  await page.keyboard.press('Space')
  await expect(bar.getByRole('button', { name: '이어서 수련' })).toBeVisible()
  await page.clock.fastForward('03:00')
  await expect(bar.locator('#elapsed')).toHaveText('10:00')

  await bar.getByRole('button', { name: '연무장' }).click()
  await expect(yard).not.toHaveClass(/focus-mode/)
  await expect(actions.getByRole('button', { name: '폐관 수련' })).toBeFocused()
  await expect(page.locator('#status-today-duration')).toHaveText('1시간 26분')

  await actions.getByRole('button', { name: '운기 조식' }).click()
  await expect(panelTitle(page)).toHaveText('진행 중인 수련 복구')
  await expect(dialog.locator('#recovery-name')).toHaveText('폐관 수련')
  await expect(dialog.locator('#recovery-detail')).toHaveText('알고리즘 / 폐관 수련')
  await expect(dialog.locator('#recovery-totals dt')).toHaveText([
    '저장된 순공',
    '목표',
    '마지막 저장',
  ])
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('10분')
  await page.evaluate(() => {
    const devices = navigator.mediaDevices
    const getUserMedia = devices.getUserMedia.bind(devices)
    devices.getUserMedia = async (constraints) => {
      const stream = await getUserMedia(constraints)
      window.recoveryVideoTrack = stream.getVideoTracks()[0]
      return stream
    }
  })
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await expect(yard).toHaveClass(/focus-mode/)
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeFocused()
  expect(await page.evaluate(() => window.recoveryVideoTrack.readyState)).toBe('live')

  await page.clock.fastForward('16:00')
  await expect(bar.locator('#elapsed')).toHaveText('26:00')
  await expect(bar.locator('.session-status')).toHaveText('목표 달성')
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeVisible()
  await page.keyboard.press('f')
  await expect(yard).toHaveClass(/timer-view/)
  await expect(bar.getByRole('button', { name: '몰입 보기 닫기' })).toBeVisible()
  await page.keyboard.press('f')
  await expect(yard).not.toHaveClass(/timer-view/)

  await page.keyboard.press('Escape')
  await expect(panelTitle(page)).toHaveText('출관할까요?')
  await expect(dialog.locator('#end-summary')).toHaveText('26:00')
  await dialog.getByRole('button', { name: '출관' }).click()

  await expect(panelTitle(page)).toHaveText('수련 상세')
  await expect(yard).not.toHaveClass(/focus-mode/)
  const body = dialog.locator('.record-detail-body')
  await expect(body.locator('h3')).toHaveText('폐관 수련')
  await expect(body.locator('.record-inspect-meta')).toHaveText(
    /12월 2일 \(수\) 13:00\s*알고리즘\s*카메라 연결/,
  )
  await expect(body.locator('.record-detail-metrics dt')).toHaveText([
    '계획 순공',
    '실제 순공',
    '달성률',
    '넘친 시간',
    '수련 내공',
  ])
  await expect(body.locator('.record-detail-metrics dd')).toHaveText([
    '25분',
    '26분',
    '104%',
    '1분',
    '+31 (폐관 보너스 +5)',
  ])
  await expect(body.locator('.record-segments span')).toHaveCount(3)
  await expect(body.locator('.record-legend span')).toHaveText(['집중', '일시정지'])
  await expect(body.locator('.record-events tbody td:nth-child(2)')).toHaveText([
    '수련 시작',
    '수동 일시정지',
    '수련 재개',
    '목표 달성',
    '출관',
  ])
  await expect(body.locator('.record-events tbody td:nth-child(3)')).toHaveText([
    '10분',
    '3분',
    '16분',
    '—',
    '—',
  ])
  const finish = dialog.locator('[data-record-finish-actions]')
  await expect(finish.getByRole('button', { name: '계획 완료 처리' })).toBeHidden()
  expect(api.activeSession).toBeNull()
  await finish.getByRole('button', { name: '다음 계획 수련 준비 ›' }).click()
  await expect(panelTitle(page)).toHaveText('폐관 수련')
  await expect(dialog.locator('#selected-task')).toHaveText('정규화 개념 정리')
  await page.keyboard.press('Escape')
  await expect(page.locator('#status-today-duration')).toHaveText('1시간 26분')
  await openFromNav(page, '수련 일정')
  const record = dialog.locator('.schedule-record', { hasText: '폐관 수련' })
  await expect(record).toContainText('계획 없이 한 수련')
  await expect(record).toContainText('26분')
})

test('계획에서 시작한 폐관 수련: 수련 중 표시, 중도 출관 패널티, 계획 완료 처리', async ({
  page,
}) => {
  await enterYard(page, { paused: true })
  const dialog = panel(page)
  await openFromNav(page, '수련 일정')
  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '정규화 개념 정리' }).click()
  await dialog.getByRole('button', { name: '폐관 준비' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.locator('input[name="subject"]')).toHaveValue('데이터베이스')
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()

  const bar = page.locator('.session-bar')
  await expect(bar.locator('#session-task')).toHaveText('정규화 개념 정리')
  await expect(bar.locator('#session-target')).toHaveText('50:00')
  await expect(page.locator('#yard-side')).toBeHidden()
  await page.clock.fastForward('20:00')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await bar.getByRole('button', { name: '연무장' }).click()

  await openFromNav(page, '수련 일정')
  await expect(
    dialog
      .locator('#journal-schedule-list .plan-task', { hasText: '정규화 개념 정리' })
      .locator('.side-plan-state'),
  ).toHaveText('수련 중')
  await page.keyboard.press('Escape')
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await page.keyboard.press('Escape')
  await dialog.getByRole('button', { name: '출관' }).click()

  const body = dialog.locator('.record-detail-body')
  await expect(body.locator('.record-inspect-meta')).toContainText('데이터베이스')
  await expect(body.locator('.record-inspect-meta')).toContainText('정보처리기사')
  await expect(body.locator('.record-detail-metrics dd')).toHaveText([
    '50분',
    '20분',
    '40%',
    '+10 (패널티 0.5배)',
  ])
  const finish = dialog.locator('[data-record-finish-actions]')
  await expect(finish.locator('[data-record-save-error]')).toBeHidden()
  await finish.getByRole('button', { name: '계획 완료 처리' }).click()
  await expect(finish.getByRole('button', { name: '계획 완료' })).toBeDisabled()
  await expect(finish.getByRole('button', { name: '다음 계획 수련 준비 ›' })).toBeVisible()

  await dialog.getByRole('button', { name: '연무장으로' }).click()
  await openFromNav(page, '수련록')
  await expect(panelTitle(page)).toHaveText('수련록')
  await dialog.locator('[data-record-day][aria-current="date"]').click()
  await expect(dialog.locator('#record-day-label')).toHaveText('오늘')
  await expect(dialog.locator('.record-entry').last()).toContainText('정규화 개념 정리 (20분)')
  await page.keyboard.press('Escape')
  await expect(page.locator('#status-totals dd').last()).toHaveText('3/5 완료')
  await openFromNav(page, '수련 일정')
  await expect(
    dialog.locator('#journal-schedule-list .plan-task', { hasText: '정규화 개념 정리' }),
  ).toContainText('20분 / 50분')
})

test('운기 조식: 매화 처마 풍경에서 시간 제한 없이 재고 마쳐요', async ({ page }) => {
  await enterYard(page, { paused: true })
  const dialog = panel(page)
  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  await expect(panelTitle(page)).toHaveText('운기 조식')
  await expect(dialog.locator('[data-setup-breathing]')).toHaveText(
    '시간 제한 없이 자유롭게 수련하고, 실제로 공부한 만큼 내공을 얻어요.',
  )
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.locator('.prepare-places label')).toHaveText([
    /매화 처마/,
    /화산 연무장/,
    /화산 운해정/,
  ])
  await expect(dialog.getByLabel('매화 처마')).toBeChecked()
  const skyTime = dialog.locator('select[name="skyTime"]')
  await expect(skyTime).toBeEnabled()
  await expect(skyTime.locator('option:not([hidden])')).toHaveText([
    '하루 풍경 순환',
    '실제 시각에 맞춤',
  ])
  await dialog.getByLabel('화산 연무장').check()
  await expect(skyTime).toBeDisabled()
  await dialog.getByLabel('매화 처마').check()
  await expect(dialog.locator('.prepare-line')).toBeHidden()
  await expect(dialog.locator('.prepare-incense')).toBeHidden()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await selectSubject(page, '자유 수련', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()

  const yard = page.locator('main.yard')
  await expect(yard).toHaveAttribute('aria-label', '운기 조식')
  await expect(page.locator('.breathing-landscape')).toBeVisible()
  await expect(page.locator('.static-landscape:visible')).toHaveCount(0)
  const bar = page.locator('.session-bar')
  await expect(bar).toHaveAttribute('aria-label', '진행 중인 운기 조식')
  await expect(bar.locator('.session-goal')).toBeHidden()
  await expect(bar.locator('#session-progress')).toBeHidden()
  await expect(bar.getByRole('button', { name: '마치기' })).toBeVisible()

  await page.clock.fastForward('42:00')
  await expect(bar.locator('#elapsed')).toHaveText('42:00')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await expect(bar.getByRole('button', { name: '연무장' })).toBeHidden()
  await bar.getByRole('button', { name: '이어서 수련' }).click()

  await page.keyboard.press('Escape')
  await expect(panelTitle(page)).toHaveText('운기 조식을 마칠까요?')
  await dialog.getByRole('button', { name: '계속 재기' }).click()
  await expect(dialog).toBeHidden()
  await expect(yard).toHaveClass(/focus-mode/)
  await page.keyboard.press('Escape')
  await dialog.getByRole('button', { name: '마치기' }).click()

  const body = dialog.locator('.record-detail-body')
  await expect(body.locator('h3')).toHaveText('운기 조식')
  await expect(body.locator('.record-detail-metrics dt')).toHaveText(['실제 순공', '수련 내공'])
  await expect(body.locator('.record-detail-metrics dd')).toHaveText(['42분', '+42'])
  await expect(body.locator('.record-events tbody td:nth-child(2)').last()).toHaveText(
    '운기 조식 종료',
  )
  await expect(dialog.locator('[data-record-finish-actions]')).toBeHidden()
})

/** 1. 새로고침으로 복구한 진행 중 시간은 복구 화면에 표시하고 확정 순공에는 미반영 */
test('새로고침해도 하던 수련을 일시정지 상태로 되살려요', async ({ page }) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘', minutes: 30 })
  await page.clock.fastForward('07:00')
  await expect(page.locator('#elapsed')).toHaveText('07:00')
  await page.reload()
  await expect(page.locator('main.yard')).toBeVisible()
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)
  await expect(page.locator('#status-today-duration')).toHaveText('1시간 26분')

  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('진행 중인 수련 복구')
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('7분')
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.locator('#elapsed')).toHaveText('07:00')
  await page.clock.fastForward('01:00')
  await expect(page.locator('#elapsed')).toHaveText('08:00')
})

test('개발 모드에서 카메라 없이 입관하고 이어서 출관해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await page.evaluate(() => {
    window.cameraRequests = 0
    navigator.mediaDevices.getUserMedia = () => {
      window.cameraRequests += 1
      return Promise.reject(new DOMException('denied', 'NotAllowedError'))
    }
  })
  const dialog = panel(page)
  const actions = page.locator('.training-actions')
  await actions.getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('button', { name: '다음' })).toBeDisabled()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '카메라 없이 테스트' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  const bar = page.locator('.session-bar')
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeVisible()
  await page.clock.fastForward('02:00')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await bar.getByRole('button', { name: '연무장' }).click()
  await actions.getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '카메라 없이 이어하기' }).click()
  await expect(bar.locator('#elapsed')).toHaveText('02:00')
  await bar.getByRole('button', { name: '출관' }).click()
  await dialog.getByRole('button', { name: '출관', exact: true }).click()
  await expect(panelTitle(page)).toHaveText('수련 상세')
  expect(await page.evaluate(() => window.cameraRequests)).toBe(0)
  const start = api.calls.find(({ type }) => type === 'start-session')
  expect(start.body.kind).toBe('SECLUSION')
  expect(api.calls.filter(({ type }) => type === 'end-session')).toHaveLength(1)
})

test('카메라 권한이 없거나 꺼지면 다음 단계로 가지 않아요', async ({ page }) => {
  await page.addInitScript(() => {
    navigator.mediaDevices.getUserMedia = () =>
      Promise.reject(new DOMException('denied', 'NotAllowedError'))
  })
  await enterYard(page)
  const dialog = panel(page)
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.locator('.prepare-camera [role="status"]')).toHaveText(
    '브라우저에서 카메라 권한을 확인해 주세요.',
  )
  await expect(dialog.getByRole('button', { name: '다음' })).toBeDisabled()
  await dialog.getByRole('button', { name: '이전' }).click()
  await expect(dialog.getByRole('heading', { name: '수련 보상' })).toBeFocused()
})

test('카메라를 끄면 다시 켤 때까지 시작할 수 없어요', async ({ page }) => {
  await enterYard(page, { paused: true })
  const dialog = panel(page)
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await selectSubject(page, '영어', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '이전' }).click()
  await dialog.getByRole('button', { name: '카메라 끄기' }).click()
  await expect(dialog.locator('video[aria-label="카메라 미리보기"]')).toBeHidden()
  await expect(dialog.getByRole('button', { name: '다음' })).toBeDisabled()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('button', { name: '시작' })).toBeEnabled()
})

test('과목을 고르지 않으면 수련 환경에서 멈춰요', async ({ page }) => {
  await enterYard(page)
  const dialog = panel(page)
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('heading', { name: '수련 환경' })).toBeVisible()
  expect(
    await dialog.locator('input[name="subject"]').evaluate((input) => input.validity.valueMissing),
  ).toBe(true)
})

test('입관 응답을 받지 못하면 같은 요청으로 재시도해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  let firstRequest
  await page.route('**/api/sessions', async (route) => {
    if (firstRequest) {
      await route.fallback()
      return
    }
    firstRequest = route.request().postDataJSON()
    await route.abort('failed')
  })

  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '입관을 확인하지 못했어요. 다시 시도해 주세요.',
  )
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  expect(api.calls.find(({ type }) => type === 'start-session').body).toEqual(firstRequest)
  expect(firstRequest).toMatchObject({ kind: 'BREATHING', targetSeconds: null })
})

test('서버의 같은 기기 수련을 로컬 기록 없이 복구하고 오래 끊긴 시간과 카메라 오류를 안내해요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  const device = await page.evaluate(() => localStorage.getItem('learning-mate-client-device-id'))
  const began = new Date('2026-12-02T12:00:00+09:00').toISOString()
  api.activeSession = {
    id: '660ab044-0707-430b-b21b-7d1296a5af7f',
    clientDeviceId: device,
    title: '서버에 남은 수련',
    startedAt: began,
    lastSeenAt: new Date('2026-12-02T12:02:00+09:00').toISOString(),
    focusSecondsSoFar: 120,
    targetSeconds: null,
    placeCode: 'PLUM',
  }
  await page.reload()
  const dialog = panel(page)
  await expect(dialog.getByRole('heading', { name: '서버에 남은 수련' })).toBeVisible()
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('2분')
  await expect(
    dialog.getByText('2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.'),
  ).toBeVisible()
  await page.evaluate(() => {
    navigator.mediaDevices.getUserMedia = () =>
      Promise.reject(new DOMException('denied', 'NotAllowedError'))
  })
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '카메라 권한과 연결을 확인한 뒤 다시 시도해 주세요.',
  )
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)

  // 이전 새로고침에서 저장한 시각이 있어도 서버 공백을 안내해요.
  await page.reload()
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('2분')
  await expect(
    dialog.getByText('2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.'),
  ).toBeVisible()
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.locator('#elapsed')).toBeVisible()
  await expect(page.locator('#elapsed')).toHaveText('02:00')
  await page.clock.runFor(3000)
  await expect(page.locator('#elapsed')).toHaveText('02:03')
})

test('입관 중 다른 기기의 수련을 발견하면 이어하기 대신 다른 기기 출관을 제공해요', async ({
  page,
}) => {
  const api = await enterYard(page)
  await page.route('**/api/sessions', async (route) => {
    api.activeSession = { id: '660ab044-0707-430b-b21b-7d1296a5af7f', clientDeviceId: '다른 기기' }
    await route.fallback()
  })
  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await expect(dialog.getByRole('button', { name: '카메라 끄기' })).toBeVisible()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('status')).toHaveText('다른 기기에서 수련 중이에요.')
  await expect(dialog.getByRole('button', { name: '카메라 확인 후 이어하기' })).toHaveCount(0)
  await dialog.getByRole('button', { name: '그 수련 출관하기' }).click()
  await expect(dialog.getByText('3분', { exact: true })).toBeVisible()
  expect(api.activeSession).toBeNull()
})

test('수련 중 로그아웃은 출관을 저장한 뒤에만 진행해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘', minutes: 30 })
  await page.clock.fastForward('02:00')
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await bar.getByRole('button', { name: '연무장' }).click()
  await openFromNav(page, '설정')
  await panel(page).getByRole('button', { name: '로그아웃', exact: true }).click()
  const confirm = page.getByRole('dialog', { name: '로그아웃할까요?' })
  await expect(confirm.getByText('수련 중에는 출관한 뒤 로그아웃할 수 있어요')).toBeVisible()
  await confirm.getByRole('button', { name: '출관하고 로그아웃' }).click()
  await expect
    .poll(() =>
      api.calls
        .filter(({ type }) => ['end-session', 'logout'].includes(type))
        .map(({ type }) => type),
    )
    .toEqual(['end-session', 'logout'])
  expect(api.activeSession).toBeNull()
})

test('출관 응답을 잃으면 새로고침 뒤 같은 시각으로 재시도하고 다시 입관할 수 있어요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  let firstEnd
  await page.route('**/api/sessions/*/end', async (route) => {
    if (!firstEnd) {
      firstEnd = route.request().postDataJSON().endedAt
      await route.abort('failed')
      return
    }
    await route.fallback()
  })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  const firstSession = api.activeSession.id
  await page.clock.fastForward('02:00')
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '마치기', exact: true }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '출관을 확인하지 못했어요. 다시 시도해 주세요.',
  )
  await expect(dialog.getByRole('button', { name: '계속 재기' })).toBeDisabled()

  await page.reload()
  await expect(panelTitle(page)).toHaveText('운기 조식을 마칠까요?')
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(panelTitle(page)).toHaveText('수련 상세')
  expect(api.calls.filter(({ type }) => type === 'end-session')).toEqual([
    {
      type: 'end-session',
      sessionId: firstSession,
      clientDeviceId: await page.evaluate(() =>
        localStorage.getItem('learning-mate-client-device-id'),
      ),
      endedAt: firstEnd,
    },
  ])
  expect(api.activeSession).toBeNull()
  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  expect(api.activeSession.id).not.toBe(firstSession)
})

test('1초 미만 수련을 마치면 수련록에 남기지 않아요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  await page.locator('.session-bar').getByRole('button', { name: '마치기', exact: true }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(dialog.getByText('1초 미만 수련은 수련록에 남기지 않아요.')).toBeVisible()
  expect(api.activeSession).toBeNull()
})

test('저장했던 수련이 자동 종료됐으면 새로고침할 때 서버 결과를 보여 줘요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  api.autoEndedSession = {
    ...api.activeSession,
    focusSeconds: 120,
    endReason: 'CONNECTION_LOST',
  }
  api.activeSession = null
  await page.reload()
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('자동 종료된 수련 결과')
  await expect(dialog.getByText('연결이 오래 끊겨 수련이 자동으로 끝났어요.')).toBeVisible()
  await expect(dialog.getByText('2분', { exact: true })).toBeVisible()
})

test('수련 이벤트를 즉시 재전송하고 빈 하트비트와 페이지 종료 이벤트를 보내요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  await page.clock.fastForward(30_000)
  const batches = () =>
    api.calls.filter(({ type }) => type === 'session-events').map(({ body }) => body)
  await expect.poll(() => batches().some(({ events }) => !events.length)).toBe(true)

  let lost
  await page.route('**/api/sessions/*/events', async (route) => {
    const body = route.request().postDataJSON()
    if (!lost && body.events[0]?.type === 'PAUSE') {
      lost = body.events[0]
      await route.abort('failed')
      return
    }
    await route.fallback()
  })
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지', exact: true }).click()
  await expect(page.getByText('연결이 끊겨 일시정지했어요.')).toBeVisible()
  expect(lost).toMatchObject({ type: 'PAUSE', source: 'USER' })
  await page.evaluate(() => window.dispatchEvent(new Event('online')))
  await expect.poll(() => batches().flatMap(({ events }) => events)).toContainEqual(lost)

  await bar.getByRole('button', { name: '이어서 수련', exact: true }).click()
  await expect
    .poll(() => batches().flatMap(({ events }) => events))
    .toContainEqual(expect.objectContaining({ type: 'FOCUS', source: 'USER' }))
  await page.evaluate(() => {
    const fetch = window.fetch.bind(window)
    window.fetch = (input, options) => {
      if (options?.keepalive && String(input).endsWith('/events')) {
        document.documentElement.dataset.eventKeepalive = 'true'
      }
      return fetch(input, options)
    }
    window.dispatchEvent(new PageTransitionEvent('pagehide'))
  })
  await expect(page.locator('html')).toHaveAttribute('data-event-keepalive', 'true')
  await expect
    .poll(() => batches().flatMap(({ events }) => events))
    .toContainEqual(expect.objectContaining({ type: 'PAUSE', source: 'SYSTEM', reason: 'HIDDEN' }))
})
