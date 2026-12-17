# 홈과 키보드 탐색

[원본 frontend/e2e/yard.spec.js](../../../frontend/e2e/yard.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

일곱 메뉴와 방향키, 선택창 닫기, 이전 화면과 초점 복귀를 검증한다.

## 핵심 코드

```javascript
// 수정 · 홈과 키보드 탐색
import { expect, test } from '@playwright/test'
import { chooseTraining, enterYard, openFromNav, panel, panelTitle } from './support.js'
// ... 기존 구현 생략
test('하단 7개 메뉴를 손가락과 방향키로 이동하고 선택창을 닫는다', async ({ page }) => {
  await enterYard(page)
  const nav = page.locator('.yard-navigation')
  await expect(nav.locator('button')).toHaveText([
    '일정',
    '기록',
    '통계',
    '수련',
    '퀘스트',
    '랭킹',
    '영웅담',
  ])
  const train = nav.getByRole('button', { name: '수련', exact: true })
  await train.focus()
  await page.keyboard.press('ArrowRight')
  await expect(nav.getByText('퀘스트')).toBeFocused()
  await page.keyboard.press('End')
  await expect(nav.getByText('영웅담')).toBeFocused()
  await page.keyboard.press('Home')
  await expect(nav.getByText('일정')).toBeFocused()
  await train.click()
  await expect(train).toHaveAttribute('aria-current', 'page')
  await expect(panel(page).locator('.close-button')).toBeFocused()
  await page.mouse.click(10, 10)
  await expect(panel(page)).toBeHidden()
  await expect(train).toBeFocused()
})
```
