import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('카테고리로 방을 고르고, 비밀번호 방에 닉네임·상태 메시지·영물로 들어가요', async ({
  page,
}) => {
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.locator('.room-card')).toHaveCount(6)
  await dialog.locator('[data-room-category="공무원"]').click()
  await expect(dialog.locator('.room-card')).toHaveCount(1)
  await dialog.getByRole('button', { name: '공시 합격 기원 화산방 입장' }).click()

  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('.room-rules li').first()).toHaveText(
    '닉네임 뒤에 직렬을 붙여 주세요. 예) 청연_일행',
  )
  await dialog.locator('input[name="password"]').fill('1111')
  await dialog.locator('input[name="nickname"]').fill('청연_일행')
  await dialog.locator('input[name="status"]').fill('행정법 총론')
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(dialog.locator('.room-join-error')).toHaveText('비밀번호가 맞지 않아요.')
  await dialog.locator('input[name="password"]').fill('0412')
  await dialog.getByRole('button', { name: '입장하기' }).click()

  await expect(panelTitle(page)).toHaveText('공시 합격 기원 화산방')
  const me = dialog.locator('[data-seat="me"]')
  await expect(me).toContainText('청연_일행 (나)')
  await expect(me).toContainText('행정법 총론')
  await expect(dialog.locator('.room-seat')).toHaveCount(20)
  await expect(dialog.locator('.room-footer')).toContainText('영물로 앉음')
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await expect(panelTitle(page)).toHaveText('문파')
})

test('카메라 모습은 영상 공유 동의가 있어야 들어가고, 공지에 답변을 달아요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await dialog.locator('input[name="nickname"]').fill('청연_SQL')
  await dialog.locator('input[value="camera"]').check()
  const enter = dialog.getByRole('button', { name: '입장하기' })
  await expect(enter).toBeDisabled()
  await dialog.getByLabel('이 방 멤버에게 카메라 영상 공유에 동의해요').check()
  await enter.click()

  await expect(panelTitle(page)).toHaveText('정처기 실기 D-11 합숙')
  await expect(dialog.locator('[data-seat="me"] img.seat-camera')).toBeVisible()
  await expect(dialog.locator('[data-room-studying]')).toHaveText('6명')
  await dialog.locator('.room-notice-bar').click()
  await expect(panelTitle(page)).toHaveText('방 소개와 공지')
  await expect(dialog.locator('.room-notice-compose')).toHaveCount(0)
  const reply = dialog.locator('[data-notice="notice-1"] input[name="reply"]')
  await reply.fill('저도 참여해요!')
  await reply.press('Enter')
  await expect(dialog.locator('[data-notice="notice-1"] .room-replies li').last()).toHaveText(
    /청연_SQL\s*저도 참여해요!/,
  )
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await expect(panelTitle(page)).toHaveText('정처기 실기 D-11 합숙')
})

test('방을 만들고 방장으로 들어가 공지를 올려요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '+ 방 만들기' }).click()
  await expect(panelTitle(page)).toHaveText('방 만들기')
  const name = dialog.locator('input[name="name"]')
  await name.fill('   ')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  expect(await name.evaluate((input) => input.validationMessage)).toBe('방 이름을 적어 주세요.')
  await name.fill('새벽 수련')
  await dialog.locator('select[name="category"]').selectOption('어학')
  await dialog.locator('input[name="capacity"]').fill('31')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  await expect(panelTitle(page)).toHaveText('방 만들기')
  await dialog.locator('input[name="capacity"]').fill('4')
  await dialog.locator('input[name="locked"]').check()
  await dialog.locator('input[name="password"]').fill('12')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  expect(
    await dialog.locator('input[name="password"]').evaluate((input) => input.validationMessage),
  ).toBe('비밀번호는 숫자 4~8자리로 정해 주세요.')
  await dialog.locator('input[name="password"]').fill('1234')
  await dialog.getByRole('button', { name: '방 만들기' }).click()

  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('input[name="password"]')).toHaveCount(0)
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(panelTitle(page)).toHaveText('새벽 수련')
  await expect(dialog.locator('.room-seat')).toHaveCount(4)
  await dialog.locator('.room-notice-bar').click()
  await dialog.locator('textarea[name="notice"]').fill('내일은 6시에 모여요')
  await dialog.getByRole('button', { name: '공지 올리기' }).click()
  await expect(dialog.locator('.room-notice-body').first()).toHaveText('내일은 6시에 모여요')

  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await expect(dialog.locator('.room-card').first()).toContainText('새벽 수련')
  await expect(dialog.locator('.room-card').first()).toContainText('1/4명')
})

test('랭킹에서 화산파 누적 내공과 이번 주 내공 순위를 봐요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '랭킹')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('화산파 랭킹')
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('47위')
  await expect(dialog.locator('.ranking-me')).toContainText('청연 (나)')
  await expect(dialog.locator('.ranking-me')).toContainText('680')
  await dialog.locator('#ranking-week-tab').click()
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('21위')
  await expect(dialog.locator('.ranking-podium li').nth(1)).toContainText('홍매')
})
