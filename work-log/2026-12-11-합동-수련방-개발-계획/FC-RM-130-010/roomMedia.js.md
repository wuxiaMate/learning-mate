# roomMedia.js

[원본 파일](../../../frontend/src/stores/roomMedia.js)

방 전용 영상 스트림과 WebRTC 연결을 관리한다. 양측에서 같은 제안을 동시에 보내지 않도록 멤버 ID로 제안자를 고르고, 원격 설명 전에 도착한 ICE는 모아서 처리한다.

```javascript
import { defineStore } from 'pinia'

export const useRoomMediaStore = defineStore('roomMedia', () => {
  // ... 소켓과 영상 상태 생략
  function updatePeers(members) {
    const others = new Set(members.filter((id) => id !== memberId))
    for (const id of peers.keys()) if (!others.has(id)) closePeer(id)
    if (!localStream.value || !memberId) return
    for (const id of others) {
      if (!peers.has(id) && memberId < id) offer(id, getPeer(id)) // 추가
    }
  }
  // ... 영상 트랙과 메시지 처리 생략
})
```
