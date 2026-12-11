# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

자신의 자리 버전을 보관하고 사용자가 송출을 중단하면 현재 화면의 카메라 상태를 해제한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 입장 상태 생략
  function stopSharing() {
    const seat = myProfile(getRoom(joinedRoom.value))
    if (seat) {
      seat.cameraAgreed = false
      seat.display = 'pet'
    }
    media.stopCamera()
  }
})
```
