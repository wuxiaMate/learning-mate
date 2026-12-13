# quest-integration.spec.js · 브라우저-통합-검증

[원본](../../../frontend/e2e/quest-integration.spec.js) · [작업 기록](../README.md)

격리된 실제 서버에서 두 로그인 세션과 다른 회원을 비교한다. 실서버 두 기기 수령 검증과 모의 테스트 격리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 추가 · 격리된 실제 서버에서 두 로그인 세션과 다른 회원을 비교한다
import { randomUUID } from 'node:crypto'
import { expect, test } from '@playwright/test'
import { openFromNav, panel } from './support.js'

const member = process.env.QUEST_E2E_MEMBER
const other = process.env.QUEST_E2E_OTHER
test.skip(!member || !other, '격리된 테스트 DB의 신규 계정 두 개가 필요한 실제 지급 검증')

/** 1. 실제 서버 성공 응답을 확인한 뒤 공통 본문에서 데이터 추출 */
async function data(response) {
  expect(response.ok(), await response.text()).toBeTruthy()
  return (await response.json()).data
}

/**
 * 1. 첫 계정에서 운기 조식 종료 후 회차 메모 저장
 * 2. 두 기기에서 동일한 목록과 수령 결과 확인
 * 3. 다른 회원의 진행도와 잔액 분리 검증
 */
test('실제 서버에서 퀘스트를 수령하고 다른 기기와 계정의 결과를 확인한다', async ({
  page,
  browser,
  baseURL,
}) => {
  const mobile = await browser.newPage({ baseURL, viewport: { width: 390, height: 844 } })
  try {
    const login = (device, nickname) =>
      device.request.post('/api/dev/login', { data: { nickname } }).then(data)
    await login(page, member)
    await login(mobile, member)
    const serverTime = (await data(await page.request.get('/api/quests'))).serverTime
    const clientDeviceId = randomUUID()
    const record = await data(
      await page.request.post('/api/sessions', {
        data: {
          clientKey: randomUUID(),
          clientDeviceId,
          kind: 'BREATHING',
          title: '운해정 복습',
          placeCode: 'PAVILION',
          startedAt: new Date(Date.parse(serverTime) - 7200000).toISOString(),
        },
      }),
    )
    await data(
      await page.request.post('/api/sessions/' + record.id + '/end', {
        data: { clientDeviceId, endedAt: serverTime },
      }),
    )
    await data(
      await page.request.patch('/api/records/' + record.id, {
        data: { title: '운해정 복습', note: '다시 풀기' },
      }),
    )
    const detail = await data(await mobile.request.get('/api/records/' + record.id))
    expect(detail.record.note).toBe('다시 풀기')
    const before = await data(await page.request.get('/api/growth'))
    expect(before.innerPower).toBe(120)
    for (const device of [page, mobile]) {
      await device.goto('/')
      await openFromNav(device, '퀘스트')
      await expect(panel(device).locator('li progress')).toHaveCount(4)
    }
    expect(await panel(mobile).locator('.quest-body strong').allTextContents()).toEqual(
      await panel(page).locator('.quest-body strong').allTextContents(),
    )
    const row = panel(page).locator('li:has(.quest-claim)').first()
    const reward = Number((await row.locator('.quest-reward').innerText()).split('+')[1])
    await row.locator('button').click()
    await expect(panel(page).locator('.claimed')).toHaveCount(1)
    await panel(mobile).locator('.quest-claim').first().click()
    await expect(panel(mobile).locator('.claimed')).toHaveCount(1)
    await expect(panel(mobile).getByText('이미 받은 보상이에요.')).toBeVisible()
    await mobile.reload()
    await expect(mobile.locator('.today-power')).toHaveText('오늘 내공 ' + (120 + reward))
    await expect(mobile.locator('.yard-character-info progress')).toHaveAttribute(
      'value',
      String(120 + reward),
    )
    await login(mobile, other)
    const separate = await data(await mobile.request.get('/api/quests'))
    expect(separate.daily.quests.every((q) => q.status === 'IN_PROGRESS')).toBe(true)
    expect((await data(await mobile.request.get('/api/growth'))).innerPower).toBe(0)
  } finally {
    await mobile.close()
  }
})
```
