# 실행 화면과 목차 생성

[원본 frontend/e2e/wireframe.spec.js](../../../frontend/e2e/wireframe.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

390×844의 실제 Vue 화면을 저장한다. 예시 수련방과 절기 현황을 재현하고 가로 넘침을 감지한다.

## 핵심 코드

```javascript
// 수정 · 실행 화면과 목차 생성
import { mkdirSync, writeFileSync } from 'node:fs'
import { join, relative, sep } from 'node:path'
import { expect, test } from '@playwright/test'
import {
  NOW,
  mockApi,
  mockExampleRoomDirectory,
  chooseTraining,
  openFromNav,
  panel,
  selectSubject,
} from './support.js'
// ... 기존 구현 생략
async function capture(page, path, { keepPointer = false } = {}) {
  await page.evaluate(() => document.fonts.ready)
  await page.waitForLoadState('networkidle')
  if (!keepPointer) await page.mouse.move(1919, 1079)
  await page.waitForTimeout(250)
  const overflow = await page
    .locator('html, .app-frame, dialog[open], dialog[open] > .panel-content')
    .evaluateAll((nodes) =>
      nodes
        .filter((el) => el.scrollWidth > el.clientWidth + 1)
        .map((el) => el.className || el.tagName),
    )
  expect(overflow, '화면 가로 넘침').toEqual([])
  const png = await page.screenshot()
  const webp = await page.evaluate(async (base64) => {
    const blob = await (await fetch('data:image/png;base64,' + base64)).blob()
    const bitmap = await createImageBitmap(blob)
    const canvas = new OffscreenCanvas(bitmap.width, bitmap.height)
    canvas.getContext('2d').drawImage(bitmap, 0, 0)
    const out = await canvas.convertToBlob({ type: 'image/webp', quality: 0.9 })
    const bytes = new Uint8Array(await out.arrayBuffer())
    let binary = ''
    for (let index = 0; index < bytes.length; index += 0x8000) {
      binary += String.fromCharCode(...bytes.subarray(index, index + 0x8000))
    }
    return btoa(binary)
  }, png.toString('base64'))
  writeFileSync(path, Buffer.from(webp, 'base64'))
}
// ... 기존 구현 생략
function indexHtml() {
  const frontend = relative(OUT, process.cwd()).split(sep).join('/') || '.'
  const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;')
  const toc = GROUPS.map(
    (group, index) => `<a href="#group-${index + 1}">${escape(group.title)}</a>`,
  ).join('')
// ... 기존 구현 생략
}

test('목차', () => {
  mkdirSync(OUT, { recursive: true })
  writeFileSync(join(OUT, 'index.html'), indexHtml())
})
```
