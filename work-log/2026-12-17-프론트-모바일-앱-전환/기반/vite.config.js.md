# 개발 서버와 인증 프록시

[원본 frontend/vite.config.js](../../../frontend/vite.config.js) · [작업 기록](../README.md)

## 역할과 변경 내용

하단 메뉴를 가리던 개발 도구는 명시적으로 켤 때만 띄운다. 별도 서버에서도 API와 소켓의 대상이 일치한다.

## 핵심 코드

```javascript
// 수정 · 개발 서버와 인증 프록시
import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// 독립된 통합 테스트에서도 기본 개발 서버와 같은 프록시 경로를 사용한다.
const backend = process.env.LEARNINGMATE_BACKEND || 'http://localhost:8080'
export default defineConfig({
  plugins: [vue(), process.env.VITE_DEVTOOLS === 'true' && vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    // 백엔드(Spring)와 같은 출처로 보이게 해서 CORS·쿠키 설정을 없앤다 (docs/backend/01-auth.md)
    proxy: {
      '/api/room-socket': { target: backend.replace(/^http/, 'ws'), ws: true },
      '/api': {
        target: backend,
        changeOrigin: true,
      },
    },
  },
})
```
