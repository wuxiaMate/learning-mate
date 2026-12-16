# TogetherJoinPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherJoinPanel.vue)

서버에서 방장 규칙과 비밀번호 필요 여부를 불러오고, 입력한 자리 정보를 전송한다.

```vue
<script setup>
import { getRoomEntry, joinRoom } from '@/api/rooms'
// ... 기존 선언 생략
async function loadEntry() {
  loadError.value = ''
  loading.value = true
  try {
    const entry = await getRoomEntry(props.itemKey, controller.signal) // 추가
    if (controller.signal.aborted) return
    rooms.rememberEntry(entry)
    // ... 내 닉네임·상태·영물 채우기 생략
  } // ... 오류와 로딩 정리 생략
}
// ... 기존 구현 생략
</script>
```
