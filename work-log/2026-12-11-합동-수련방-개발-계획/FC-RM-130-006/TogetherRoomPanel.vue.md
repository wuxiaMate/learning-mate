# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

방장이 수련방에서 멤버를 선택해 위임하고 변경 사항을 새로 읽는다.

```vue
<script setup>
import { getRoomSnapshot, transferRoomHost } from '@/api/rooms'
// ... 기존 선언 생략
async function transferHost() {
  // ... 선택과 요청 상태 검사 생략
  try {
    await transferRoomHost(room.value.id, nextHost.value, room.value.version, controller.signal) // 추가
    if (controller.signal.aborted) return
    nextHost.value = ''
    await loadSnapshot()
  } // ... 실패 처리 생략
}
</script>
```
