# 타임랩스 저장과 공유

[원본 frontend/e2e/timelapse.spec.js](../../../frontend/e2e/timelapse.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

터치 브라우저의 파일 공유 호출과 미지원 시 다운로드를 모두 확인한다.

## 핵심 코드

```javascript
// 수정 · 타임랩스 저장과 공유
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, startTraining } from './support.js'

test('타임랩스는 기기에서 촬영·재생하고 영상이 있는 수련만 찾을 수 있어요', async ({ page }) => {
// ... 기존 구현 생략
  // 터치 화면의 공유 경로와 다운로드 대체 경로를 각각 검사한다.
  if (await page.evaluate(() => matchMedia('(pointer: coarse)').matches)) {
    await page.evaluate(() => {
      navigator.canShare = ({ files }) => files.length === 1
      navigator.share = async ({ files }) => {
        window.sharedFilename = files[0].name
      }
    })
    await dialog.getByRole('button', { name: '기기에 저장' }).click()
    await expect.poll(() => page.evaluate(() => window.sharedFilename)).toMatch(/타임랩스\.webm$/)
    await expect(dialog.getByText('기기에서 파일이 저장됐는지 확인해 주세요.')).toBeVisible()
  }
  await page.evaluate(() => {
    navigator.canShare = () => false
    const click = HTMLAnchorElement.prototype.click
    HTMLAnchorElement.prototype.click = function () {
      HTMLAnchorElement.prototype.click = click // 브라우저가 이번 다운로드 요청을 무시해요.
    }
  })
// ... 기존 구현 생략
})
```
