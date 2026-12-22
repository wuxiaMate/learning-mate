import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// 독립된 통합 테스트에서도 기본 개발 서버와 같은 프록시 경로를 사용한다.
const backend = process.env.LEARNINGMATE_BACKEND || 'http://localhost:8080'
// 수련 카메라 AI 판정 서버 (docker compose의 camera-ai)
const cameraAi = process.env.LEARNINGMATE_CAMERA_AI || 'ws://127.0.0.1:8090'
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
