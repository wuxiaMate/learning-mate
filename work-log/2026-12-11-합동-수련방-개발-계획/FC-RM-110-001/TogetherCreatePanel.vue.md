# TogetherCreatePanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherCreatePanel.vue)

서버 생성 결과로 입장 준비 패널을 열고, 입력을 수정하기 전 같은 요청에는 재시도 키를 유지한다.

```vue
<script setup>
import { createRoom, ROOM_CATEGORY_LABELS } from '@/api/rooms'
// ... 선언 생략
async function create() {
  // ... 입력 검증, 요청 구성 생략
  try {
    const summary = await createRoom(request, controller.signal) // 수정
    if (controller.signal.aborted) return
    const room = rooms.rememberDirectoryRoom(summary, {
      owned: true,
      nicknameRule: request.nicknameRule,
    })
    yard.openPanel('together-join', { key: room.id })
  } // ... 오류, 정리 생략
}
</script>
```
