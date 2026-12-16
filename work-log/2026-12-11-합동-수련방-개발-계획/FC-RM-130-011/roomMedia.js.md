# roomMedia.js

[원본 파일](../../../frontend/src/stores/roomMedia.js)

끊긴 소켓을 같은 입장으로 재시도하고, 120초 만료 또는 다른 탭의 연결 교체를 구분한다.

```javascript
export const useRoomMediaStore = defineStore('roomMedia', () => {
  // ... 카메라와 소켓 처리 생략
  function expireConnection() {
    const previous = socket
    socket = undefined
    clearTimeout(retryTimer)
    clearTimeout(expiryTimer)
    previous?.close()
    connectionState.value = 'expired' // 추가
  }
  // ... 공개 상태 생략
})
```
