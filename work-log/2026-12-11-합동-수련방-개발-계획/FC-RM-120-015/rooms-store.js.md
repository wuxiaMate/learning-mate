# rooms-store.js

[원본 파일](../../../frontend/src/stores/rooms.js)

서버의 방 준비 정보, 참여 ID와 자신의 자리를 받아 패널 전환에 사용한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 선언 생략
  function acceptParticipation(result) {
    const room = rememberEntry(result.entry)
    const participant = result.entry.member
    if (!participant) return room
    // ... 멤버 자리 구성 생략
    room.members = [...room.members.filter((item) => !item.me), seat]
    room.participationId = result.participationId // 추가
    joinedRoom.value = room.id
    return room
  }
  // ... 기존 저장소 생략
})
```
