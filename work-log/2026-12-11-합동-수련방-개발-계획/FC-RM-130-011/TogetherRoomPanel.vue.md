# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

다른 멤버의 끊김과 자신의 재연결 상태를 표시하고, 새 입장은 사용자가 선택할 수 있게 한다.

```vue
<script setup>
import { joinRoom } from '@/api/rooms'
// ... 상태 선언 생략
async function rejoin() {
  // ... 중복 요청 확인 생략
  try {
    const result = await joinRoom(room.value.id, {}, controller.signal) // 추가
    if (controller.signal.aborted) return
    rooms.acceptParticipation(result)
    await loadSnapshot()
  } // ... 오류 확인 생략
}
</script>
```
