# 브라우저 구성

[원본 frontend/playwright.config.js](../../../frontend/playwright.config.js) · [작업 기록](../README.md)

## 역할과 변경 내용

PC Chrome을 기본값으로 유지하고 모바일 Chrome과 WebKit을 환경 변수로 선택한다.

## 핵심 코드

```javascript
// 수정 · 브라우저 구성
import { defineConfig } from '@playwright/test'

// 실제 Chrome에서 가짜 카메라로 수련장 전체 흐름을 확인해요.
// /api 요청은 테스트가 가로채서 응답하므로 백엔드 없이도 돌아요. (e2e/support.js)
// E2E_BASE_URL을 주면 이미 떠 있는 서버(예: vite preview로 띄운 배포용 빌드)를 확인해요.
const baseURL = process.env.E2E_BASE_URL || 'http://localhost:5173'

const webkit = process.env.E2E_BROWSER === 'webkit'
const mobile = webkit || process.env.E2E_MOBILE === '1'

export default defineConfig({
  testDir: './e2e',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  workers: 3,
  reporter: [['list']],
  use: {
    baseURL,
    browserName: webkit ? 'webkit' : 'chromium',
    channel: webkit ? undefined : 'chrome',
    headless: true,
    hasTouch: mobile,
    isMobile: mobile,
    viewport: mobile ? { width: 390, height: 844 } : { width: 1920, height: 1080 },
    locale: 'ko-KR',
    timezoneId: 'Asia/Seoul',
    permissions: webkit ? [] : ['camera'],
    launchOptions: webkit
      ? {}
      : {
          args: [
            '--use-fake-ui-for-media-stream',
            '--use-fake-device-for-media-stream',
            '--mute-audio',
          ],
        },
    trace: 'retain-on-failure',
  },
  webServer: process.env.E2E_BASE_URL
    ? undefined
    : {
        command: 'npm run dev',
        url: baseURL,
        reuseExistingServer: true,
        timeout: 120_000,
      },
})
```
