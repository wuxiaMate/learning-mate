# 화면 비교용 캡처

[원본 frontend/e2e/visual-compare.spec.js](../../../frontend/e2e/visual-compare.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

기존 시안과 Vue 탐색을 구분한다. 원본 시안 폴더가 없어도 Vue 화면을 별도로 기록한다.

## 핵심 코드

```javascript
// 수정 · 화면 비교용 캡처
import { mkdirSync } from 'node:fs'
import { pathToFileURL } from 'node:url'
import { join } from 'node:path'
import { expect, test } from '@playwright/test'
import { NOW, mockApi, mockExampleRoomDirectory, openFromNav, selectSubject } from './support.js'

// 시안(PC 수련장 최종본 v3 index.html)과 Vue 화면을 같은 시각·같은 예시 기록으로 찍어 나란히 비교해요.
// 시안 폴더가 있는 PC에서만 돌아요: PROTOTYPE_DIR=<시안 폴더> npx playwright test visual-compare
const PROTOTYPE_DIR = process.env.PROTOTYPE_DIR
const OUT = process.env.VUE_COMPARE_DIR || join('test-results', 'compare')

test.skip(
  !PROTOTYPE_DIR && !process.env.VUE_COMPARE_DIR,
  'PROTOTYPE_DIR가 없으면 시안 비교를 건너뛰어요.',
)

async function navigate(page, id) {
  const desktop = page.locator('#yard-side')
  if (await desktop.count()) {
    await page.locator('.side-toggle').click()
    const group = { records: '기록', 'record-search': '기록', stats: '통계' }[id]
    if (group) await desktop.locator('summary', { hasText: group }).click()
    if (id !== 'training') await desktop.locator('[data-open="' + id + '"]').click()
    return
  }
  return openFromNav(
    page,
    {
      schedule: '수련 일정',
      taxonomy: '과목 관리',
      records: '수련록',
      'record-search': '기록 찾기',
      stats: '순공 통계',
      together: '문파',
      settings: '설정',
      training: '수련',
    }[id],
  )
}
```
