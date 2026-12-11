# rooms-store.js

[원본 파일](../../../frontend/src/stores/rooms.js)

상세 스냅숏이 갱신될 때 현재 사용자와 방장 상태, 방 버전을 새로 기록한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 구현 생략
  function applySnapshot(snapshot) {
    // ... 데이터 준비 생략
    Object.assign(room, {
      // ... 방의 나머지 항목 생략
      owner: snapshot.hostNickname,
      owned: snapshot.seats.some((seat) => seat.me && seat.host), // 추가
      version: snapshot.roomVersion,
      // ... 자리 매핑 생략
    })
  }
})
```
