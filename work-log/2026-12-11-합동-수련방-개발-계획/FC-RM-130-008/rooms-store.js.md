# rooms-store.js

[원본 파일](../../../frontend/src/stores/rooms.js)

입장 종료 시 화면의 입장 ID와 동의를 정리하고 멤버십 종료 시 자신의 자리도 비운다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 구현 생략
  function finishExit(roomId, quit) { // 추가
    const room = getRoom(roomId)
    if (joinedRoom.value === roomId) leave()
    if (!room) return
    room.participationId = null
    if (quit) {
      room.member = false
      room.owned = false
      room.members = room.members.filter((seat) => !seat.me)
    }
  }
  // ... 기존 구현 생략
})
```
