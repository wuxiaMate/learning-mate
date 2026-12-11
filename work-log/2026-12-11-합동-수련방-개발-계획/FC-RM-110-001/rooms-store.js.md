# rooms-store.js

[원본 파일](../../../frontend/src/stores/rooms.js)

방장이 만든 방의 서버 요약을 입장 준비 패널에 전달한다. 기존 로컬 방 생성 함수와 그 함수의 비밀번호 저장을 제거했다.

```javascript
export const useRoomsStore = defineStore('rooms', () => {
  // ... 방 목록·요약 저장 생략
  function memberCount(room) {
    if (room.directoryOnly) return room.memberCount // 수정 · 서버 멤버 수 표시
    return room.members ? room.members.length : (room.count ?? 0)
  }
  // ... 기존 구현 생략
})
```
