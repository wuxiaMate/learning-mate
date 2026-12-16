# TogetherPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherPanel.vue)

방 목록과 카테고리 선택을 API에 연결한다. 이전 요청을 취소해 늦게 도착한 응답이 현재 결과를 덮지 않게 한다.

```vue
<script setup>
import { ref, watch } from 'vue'
import { ROOM_CATEGORY_LABELS, listRooms } from '@/api/rooms'
// ... 상태 선언 생략
function isFull(room) {
  return room.memberCount >= room.capacity && !room.member // 수정
}
// ... 요청 및 자리 이동 처리 생략
</script>
```
