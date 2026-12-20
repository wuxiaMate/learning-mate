# realm-characters.spec.js

[원본 파일](../../../frontend/e2e/realm-characters.spec.js)

모의 성장 응답을 바꿔 여덟 경지의 이미지 경로와 로딩, 동작, 마지막 실루엣 숨김과 퀘스트 승급을 확인한다. 투명 여백을 뺀 키가 1~5단계에서 4% 이상씩 커지고 이후에는 5단계의 2% 이내인지 확인한다.

```javascript
// 추가 - 모의 성장 응답을 바꿔 여덟 경지의 이미지 경로와 로딩, 동작, 마지막 실루엣 숨김과 퀘스트 승급을 확인한다. 투명 여백을 뺀 키가 1~5단계에서 4% 이상씩 커지고 이후에는 5단계의 2% 이내인지 확인한다.
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'

// 경지별 파일이 서로 뒤바뀌거나 배포 시 누락되면 화면에서 바로 검출한다.
async function expectCharacter(locator, name) {
  await expect(locator).toHaveAttribute('src', new RegExp('/' + name + '([.-].*)?\\.webp$'))
  await expect.poll(() => locator.evaluate((img) => img.naturalWidth)).toBe(1024)
}

// 성장 창이 열린 상태에서도 연무장과 다음 경지의 외형이 함께 갱신되어야 한다.
test('여덟 경지의 초상, 전신, 다음 실루엣과 동작을 확인한다', async ({ page }) => {
  const api = await enterYard(page)
  const names = [
    'samryu',
    'iryu',
    'ilryu',
    'jeoljeong',
    'chojeoljeong',
    'hwagyeong',
    'hyeongyeong',
    'saengsagyeong',
  ]
  const powers = [0, 1000, 3000, 8000, 15000, 30000, 50000, 80000]
  await page.locator('.yard-character-status').click()
  const figure = page.locator('[data-growth-face]')
  const preview = page.locator('.growth-silhouette-card img')
  // 원화에서 머리부터 발끝까지의 픽셀 수로 투명 여백을 제외한 키를 비교한다.
  const bodyPixels = [929, 945, 966, 958, 931, 955, 929, 942]
  const heights = []
  for (const [index, name] of names.entries()) {
    api.growth.innerPower = powers[index]
    api.growth.realm = name.toUpperCase()
    api.growth.version++
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await expectCharacter(page.locator('.yard-portrait img'), name)
    await expectCharacter(page.locator('.world .hero'), name)
    await expectCharacter(figure.locator('img'), name)
    // 동작 중의 일시적인 변형을 제외하고 두 화면의 기본 체격을 검사한다.
    const sizes = await page
      .locator('.world .hero, .growth-figure img')
      .evaluateAll((images) => images.map((image) => parseFloat(getComputedStyle(image).width)))
    expect(sizes).toHaveLength(2)
    heights.push(sizes.map((size) => (size * bodyPixels[index]) / 1024))
    for (const [view, height] of heights[index].entries()) {
      if (index > 0 && index <= 4) expect(height).toBeGreaterThan(heights[index - 1][view] * 1.04)
      if (index > 4) expect(Math.abs(height / heights[4][view] - 1)).toBeLessThan(0.02)
    }
    if (names[index + 1]) {
      await expectCharacter(preview, names[index + 1])
      await expect(preview).toHaveCSS('filter', /brightness\(0\)/)
    } else {
      await expect(preview).toHaveCount(0)
    }
    // 새 경지에서 첫 동작을 직접 골라 재생한다.
    await page.locator('[data-motion="bow"]').click()
    await expect(figure.locator('img')).toHaveClass('motion-bow')
    await expect(figure.locator('.growth-motion-bubble')).toBeAttached()
  }
})

// 수령 응답만으로 경지를 넘을 때 새로고침 없이 두 이미지가 바뀌는지 확인한다.
test('퀘스트로 승급하면 연무장 외형을 즉시 교체한다', async ({ page }) => {
  const api = await enterYard(page)
  await expectCharacter(page.locator('.yard-portrait img'), 'samryu')
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expectCharacter(page.locator('.yard-portrait img'), 'iryu')
  await expectCharacter(page.locator('.world .hero'), 'iryu')
})

```
