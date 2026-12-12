# roomMedia.js

[원본 파일](../../../frontend/src/stores/roomMedia.js)

같은 입장에서 설정을 변경할 때 기존 소켓을 유지하고 영상 의사 변경만 적용한다.

```javascript
export const useRoomMediaStore = defineStore('roomMedia', () => {
  // ... 초기화 생략
  function connect(entry) {
    if (participationId === entry.participationId && socket && connectionState.value === 'connected') {
      if (!entry.videoAgreed && wantsCamera) stopCamera()
      // ... 영상 활성화 처리 생략
      return
    }
    // ... 새 입장의 연결 처리 생략
  }
})
```
