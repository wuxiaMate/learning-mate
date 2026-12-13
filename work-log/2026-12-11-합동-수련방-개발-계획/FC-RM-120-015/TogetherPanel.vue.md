# TogetherPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherPanel.vue)

이미 멤버인 서버 방에서는 입장 준비를 건너뛰고 비밀번호 입력 없이 입장 API를 호출한다.

```vue
<script setup>
import { joinRoom } from '@/api/rooms'
// ... 기존 선언 생략
async function enterRoom(room) {
  // ... 기존 선언 생략
  if (entryRoom.directoryOnly && room.member) {
    // ... 요청 준비 생략
    try {
      const result = await joinRoom(room.id, {}, entryController.signal) // 추가
      if (entryController.signal.aborted) return
      rooms.acceptParticipation(result)
      yard.openPanel('together-room', { key: room.id })
    } // ... 오류와 상태 정리 생략
    return
  }
  // ... 새 멤버 준비 화면 이동 생략
}
</script>
```
