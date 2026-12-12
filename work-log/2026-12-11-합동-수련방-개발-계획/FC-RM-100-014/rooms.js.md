# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

공개 카드에서 입장 준비 패널로 방 요약을 전한다. 서버 입장 계약이 연결되기 전에는 서버 방의 로컬 입장을 막는다.

```javascript
import { ROOM_CATEGORY_LABELS } from '@/api/rooms'

export const useRoomsStore = defineStore('rooms', () => {
  // ... 방 요약 적재 생략
  function joinError(room, { password, nickname }) {
    if (room.directoryOnly) return '수련방 입장을 아직 이용할 수 없어요.' // 추가
    // ... 기존 구현 생략
  }
  // ... 기존 구현 생략
})
```
