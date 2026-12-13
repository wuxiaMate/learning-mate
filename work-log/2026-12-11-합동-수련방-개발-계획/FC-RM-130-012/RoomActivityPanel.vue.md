# RoomActivityPanel.vue

[원본 파일](../../../frontend/src/components/panels/RoomActivityPanel.vue)

방 활동을 한국 시각과 함께 보여 주고 이전 활동을 페이지 단위로 불러온다.

```vue
<script setup>
// ... 조회 상태 생략
function message(item) {
  const action = memberActions[item.type]
  if (action) return `${item.nickname ? item.nickname + '님이' : '멤버가'} ${action}`
  return roomActions[item.type] ?? '방 활동이 기록됐어요.'
}
// ... 조회 처리 생략
</script>
```
