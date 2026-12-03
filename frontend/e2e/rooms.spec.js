import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('초대 코드로 비공개 방에 들어가고, 영상 공유를 골라요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.locator('.room-list-row')).toHaveText([
    /알고리즘 수련방\s*수련 중\s*2\/5명\s*입장/,
    /화산 서재\s*대기 중\s*1\/4명\s*입장/,
    /정규화 합숙\s*초대 필요\s*3\/6명\s*코드 입력/,
  ])
  await dialog.getByRole('button', { name: '정규화 합숙 코드 입력' }).click()
  const invitation = dialog.getByRole('textbox', { name: '초대 코드 또는 링크' })
  await expect(invitation).toBeFocused()

  await invitation.fill('ZZZ-111')
  await dialog.getByRole('button', { name: '입장', exact: true }).click()
  await expect(dialog.locator('#room-join-form [role="status"]')).toHaveText(
    '초대 코드나 링크를 다시 확인해 주세요.',
  )
  await invitation.fill('https://learningmate.example/join/hwz-24x')
  await expect(dialog.locator('#room-join-form [role="status"]')).toBeHidden()
  await dialog.getByRole('button', { name: '입장', exact: true }).click()

  await expect(panelTitle(page)).toHaveText('영상 공유')
  await expect(dialog.locator('[data-room-name]')).toHaveText('정규화 합숙')
  const share = dialog.getByRole('button', { name: '공유하고 입장' })
  await expect(share).toBeDisabled()
  await dialog.getByLabel('카메라 영상 공유에 동의해요').check()
  await share.click()

  await expect(panelTitle(page)).toHaveText('정규화 합숙')
  await expect(dialog.locator('.room-member-line')).toHaveText(
    /청연 \(나\)\s*영상 공유 켜짐 \(예시\)\s*공유 설정/,
  )
  await dialog.getByRole('button', { name: '공유 설정' }).click()
  await expect(dialog.getByRole('button', { name: '수련방으로' })).toBeVisible()
  await dialog.getByRole('button', { name: '공유 끄기' }).click()
  await expect(dialog.locator('[data-room-sharing]')).toHaveText('영상 공유 꺼짐')

  await dialog.getByRole('button', { name: '멤버 및 연결 상태 예시 ›' }).click()
  await expect(panelTitle(page)).toHaveText('합동 수련방')
  await expect(dialog.locator('.reference-note')).toHaveText('v0.4 화면 예시')
  await expect(dialog.locator('.reference-states button')).toHaveText([
    '합동 수련방',
    '영상 공유 동의',
    '문파로',
  ])
  await dialog.locator('.reference-states').getByRole('button', { name: '영상 공유 동의' }).click()
  await expect(panelTitle(page)).toHaveText('영상 공유 동의')
  const confirm = dialog
    .locator('.reference-content')
    .getByRole('button', { name: '동의하고 공유' })
  await expect(confirm).toBeDisabled()
  await dialog.locator('.reference-content input[type="checkbox"]').check()
  await expect(confirm).toBeEnabled()
  await confirm.click()
  await expect(panelTitle(page)).toHaveText('합동 수련방')
  await dialog.locator('.reference-states').getByRole('button', { name: '문파로' }).click()
  await expect(panelTitle(page)).toHaveText('문파')
  await expect(page.locator('#yard-side').getByRole('button', { name: '문파' })).toHaveAttribute(
    'aria-current',
    'page',
  )
})

test('공개 방은 바로 영상 공유 선택으로 가고, 영상 없이 들어갈 수 있어요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '화산 서재 입장' }).click()
  await expect(panelTitle(page)).toHaveText('영상 공유')
  await dialog.getByRole('button', { name: '영상 없이 입장' }).click()
  await expect(panelTitle(page)).toHaveText('화산 서재')
  await expect(dialog.locator('[data-room-sharing]')).toHaveText('영상 공유 꺼짐')
  await dialog.getByRole('button', { name: '‹ 문파' }).click()
  await expect(panelTitle(page)).toHaveText('문파')
})

test('방을 만들고 초대 코드와 링크를 복사하고, 새 코드를 발급해요', async ({ page, context }) => {
  await context.grantPermissions(['clipboard-read', 'clipboard-write'])
  await enterYard(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '+ 방 만들기' }).click()
  await expect(panelTitle(page)).toHaveText('방 만들기')
  const name = dialog.getByRole('textbox', { name: '방 이름' })
  await name.fill('   ')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  expect(await name.evaluate((input) => input.validationMessage)).toBe('방 이름을 적어 주세요.')
  await name.fill('새벽 수련')
  await dialog.locator('select[name="visibility"]').selectOption('public')
  await dialog.locator('input[name="capacity"]').fill('4')
  await dialog.getByRole('button', { name: '방 만들기' }).click()

  await expect(panelTitle(page)).toHaveText('방 초대')
  await expect(dialog.locator('[data-room-name]')).toHaveText('새벽 수련')
  const code = dialog.locator('input[name="code"]')
  await expect(code).toHaveValue(/^[0-9A-F]{3}-[0-9A-F]{3}$/)
  const first = await code.inputValue()
  await expect(dialog.locator('input[name="link"]')).toHaveValue(
    'https://learningmate.example/join/' + first,
  )
  await dialog.getByRole('button', { name: '코드 복사' }).click()
  await expect(dialog.locator('[role="status"]')).toHaveText('복사했어요.')
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(first)
  await dialog.getByRole('button', { name: '새 코드 발급' }).click()
  await expect(dialog.locator('[role="status"]')).toHaveText('새 초대를 발급했어요.')
  await expect(code).not.toHaveValue(first)

  await dialog.getByRole('button', { name: '문파로' }).click()
  await expect(dialog.locator('.room-list-row').last()).toHaveText(
    /새벽 수련\s*대기 중\s*1\/4명\s*입장/,
  )
  const fresh = dialog.getByRole('textbox', { name: '초대 코드 또는 링크' })
  await fresh.fill(first)
  await dialog.getByRole('button', { name: '입장', exact: true }).click()
  await expect(dialog.locator('#room-join-form [role="status"]')).toHaveText(
    '초대 코드나 링크를 다시 확인해 주세요.',
  )
})
