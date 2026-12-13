# TogetherPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherPanel.vue)

기존 멤버가 바로 다시 들어올 때 영상 송출을 선택하기 전 영물 자리로 시작한다.

```vue
<script setup>
import { ref, watch } from 'vue'
// ... 기존 선언 생략
function enterRoom(room) {
  const entryRoom = rooms.rememberDirectoryRoom(room)
  const seat = rooms.myProfile(entryRoom)
  if (seat) {
    rooms.enter(entryRoom, { ...seat, display: 'pet', cameraAgreed: false }) // 수정
    yard.openPanel('together-room', { key: room.id })
  } else yard.openPanel('together-join', { key: room.id })
}
</script>
```
