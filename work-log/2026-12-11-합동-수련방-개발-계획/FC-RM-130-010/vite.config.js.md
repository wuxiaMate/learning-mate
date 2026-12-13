# vite.config.js

[원본 파일](../../../frontend/vite.config.js)

개발 환경의 동일 출처 WebSocket 업그레이드를 백엔드로 프록시한다.

```javascript
export default defineConfig({
  // ... 기존 Vite 설정 생략
  server: {
    // ... 포트 생략
    proxy: {
      '/api/room-socket': { target: 'ws://localhost:8080', ws: true }, // 추가
      // ... API 프록시 생략
    },
  },
})
```
