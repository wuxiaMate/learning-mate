# TogetherNoticePanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherNoticePanel.vue)

공지 바에서 서버 방 소개와 공지·답변을 읽는다. 요청 상태와 조회 오류 시 재시도를 표시한다.

```vue
<script setup>
import { getRoomNotices, ROOM_CATEGORY_LABELS } from '@/api/rooms'

// ... 이전 선언 생략
watch(
  [() => (serverRoom.value ? room.value.id : null), retry],
  async ([id], _, onCleanup) => {
    // ... 상태 초기화 생략
    if (!id) return
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    try {
      const result = await getRoomNotices(id, controller.signal)
      if (!controller.signal.aborted) board.value = result
    // ... 오류와 완료 처리 생략
    }
  },
  { immediate: true },
)
</script>
```
