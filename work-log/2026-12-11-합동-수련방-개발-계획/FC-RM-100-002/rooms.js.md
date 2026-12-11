# 초대 코드로 입장 삭제

[rooms.js](../../../frontend/src/stores/rooms.js)는 문파 패널에서 사용하는 방 목록과 참가 상태를 관리한다. 방을 열 때 쓰던 임의 초대 코드 생성 함수와 예시 코드 필드를 제거했다. DB의 초대 코드 스키마 정리는 FC-RM-140-005에서 다룬다.

```javascript
import { defineStore } from 'pinia'

export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 구현 생략
  function createRoom(form, owner, at) {
    const room = {
      id: crypto.randomUUID(), // 수정 · 방 식별에는 방 ID 사용
      name: form.name,
      // ... 기존 구현 생략
      owner,
      owned: true,
      description: form.description,
      nicknameRule: form.nicknameRule,
      members: [],
      // ... 기존 구현 생략
    }
    rooms.unshift(room)
    return getRoom(room.id)
  }
  // ... 기존 구현 생략
})
```
