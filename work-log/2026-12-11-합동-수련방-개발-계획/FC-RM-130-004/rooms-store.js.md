# rooms-store.js

[원본 파일](../../../frontend/src/stores/rooms.js)

서버가 집계한 순공 초와 상태를 기존 자리 컴포넌트에 전달하고, 이번 브라우저에서 동의한 카메라 표시를 유지한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 선언 생략
  function applySnapshot(snapshot) { // 추가
    const room = rememberDirectoryRoom(snapshot.room)
    const myConsent = myProfile(room)?.cameraAgreed === true
    // ... 방 정보와 참여자 매핑 생략
  }
  // ... 기존 구현 생략
})
```
