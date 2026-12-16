# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

현재 방 입장 성공 시 영상 소켓을 연결하고 명시적 퇴장 시 영상 트랙을 종료한다.

```javascript
import { useRoomMediaStore } from '@/stores/roomMedia'

export const useRoomsStore = defineStore('rooms', () => {
  const media = useRoomMediaStore()
  // ... 기존 참가, 지도 정보 생략
  function leave() {
    media.disconnect() // 추가
    // ... 기존 멤버십 캐시 갱신 생략
  }
})
```
