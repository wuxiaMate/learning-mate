# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

문파로 나갈 때 지금 입장의 영상 동의를 해제한다.

```javascript
import { defineStore } from 'pinia'

export const useRoomsStore = defineStore('rooms', () => {
  // ... 기존 선언 생략
  function leave() {
    const seat = myProfile(rooms.find((item) => item.id === joinedRoom.value))
    if (seat) {
      seat.state = 'offline'
      seat.cameraAgreed = false // 추가
    }
    joinedRoom.value = null
  }
  // ... 기존 구현 생략
})
```
