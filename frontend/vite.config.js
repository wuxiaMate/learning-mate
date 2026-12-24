import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// 독립된 통합 테스트에서도 기본 개발 서버와 같은 프록시 경로를 사용한다.
const backend = process.env.LEARNINGMATE_BACKEND || 'http://localhost:8080'
// 수련 카메라 AI 판정 서버 (docker compose의 camera-ai)
const cameraAi = process.env.LEARNINGMATE_CAMERA_AI || 'ws://127.0.0.1:8090'

// 폰 테스트용 빌드본 (tools/phone-tunnel.ps1)
// 1. 이름에 해시가 붙은 파일은 폰에 저장해 화면을 열 때마다 다시 받지 않게 한다.
// 2. 실패하거나 중간에 끊긴 요청을 실행 창에 표시한다. 주소의 ? 뒤는 남기지 않는다.
const phonePreview = {
  name: 'phone-preview',
  configurePreviewServer(server) {
    server.middlewares.use((request, response, next) => {
      const path = request.url.split('?')[0]
      if (path.startsWith('/assets/')) {
        response.setHeader('Cache-Control', 'private, max-age=31536000, immutable')
      }
      response.on('close', () => {
        const cut = !response.writableFinished
        if (!cut && response.statusCode < 400) return
        const time = new Date().toLocaleTimeString('ko-KR', { hour12: false })
        console.log(`${time} ${cut ? '끊김' : response.statusCode} ${request.method} ${path}`)
      })
      next()
    })
  },
}

export default defineConfig({
  plugins: [vue(), phonePreview, process.env.VITE_DEVTOOLS === 'true' && vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    // 폰 테스트용 Tailscale 주소 (tools/phone-tunnel.ps1)
    allowedHosts: ['.ts.net'],
    // 백엔드(Spring)와 같은 출처로 보이게 해서 CORS·쿠키 설정을 없앤다 (docs/backend/01-auth.md)
    proxy: {
      '/camera-ai': { target: cameraAi, ws: true },
      '/api/room-socket': { target: backend.replace(/^http/, 'ws'), ws: true },
      '/api/app-socket': { target: backend.replace(/^http/, 'ws'), ws: true },
      '/api': {
        target: backend,
        changeOrigin: true,
      },
    },
  },
})
