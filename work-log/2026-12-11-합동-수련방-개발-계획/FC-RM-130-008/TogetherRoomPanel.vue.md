# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

문파로 나가기와 방 그만두기를 서로 다른 행동으로 제공하고, 성공 후에만 문파 목록으로 이동한다.

```vue
<script setup>
import { leaveRoom, quitRoom } from '@/api/rooms'
// ... 기존 선언 생략
async function exitRoom(quit = false) {
  // ... 현재 방과 진행 상태 확인 생략
  try {
    if (current.directoryOnly) {
      if (quit) await quitRoom(current.id, mine.value?.id, controller.signal)
      else await leaveRoom(current.id, current.participationId, controller.signal)
      if (controller.signal.aborted) return
    }
    rooms.finishExit(current.id, quit) // 추가
    yard.openPanel('together')
  } // ... 오류 처리 생략
}
</script>
```
