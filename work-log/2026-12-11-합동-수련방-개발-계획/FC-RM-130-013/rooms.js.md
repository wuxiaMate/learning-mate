# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

새 스냅숏에서 닉네임 규칙과 현재 방의 잠금 여부를 반영한다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  function applySnapshot(snapshot) {
    // ... 상태 매핑 생략
    Object.assign(room, {
      // ... 방 정보 생략
      nicknameRule: snapshot.nicknameRule,
      passwordProtected: snapshot.room.passwordProtected,
    })
  }
})
```
