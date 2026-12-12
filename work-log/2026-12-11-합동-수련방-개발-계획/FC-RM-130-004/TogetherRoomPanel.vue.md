# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

수련방 패널을 열 때 서버에서 자리·고정 공지·순공을 조회하고, 실패 시 재시도와 목록 이동을 제공한다.

```vue
<script setup>
import { getRoomSnapshot } from '@/api/rooms'
// ... 기존 선언 생략
async function loadSnapshot() {
  loading.value = true
  loadError.value = ''
  try {
    const snapshot = await getRoomSnapshot(props.itemKey, controller.signal) // 추가
    if (!controller.signal.aborted) rooms.applySnapshot(snapshot)
  } // ... 오류와 로딩 정리 생략
}
// ... 기존 구현 생략
</script>
```
