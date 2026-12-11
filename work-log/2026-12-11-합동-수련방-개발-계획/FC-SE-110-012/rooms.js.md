# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

탈퇴 계정의 소켓과 영상 스트림을 종료하고 메모리에 남은 방과 자리 설정을 초기화한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 구현 생략
  function clearWithdrawnAccount() {
    leave()
    rooms.splice(0, rooms.length, ...starterRooms())
    Object.assign(me, { nickname: '', status: '', display: 'pet', look: 'white' })
  }
  // ... 반환 항목 생략
})
```
