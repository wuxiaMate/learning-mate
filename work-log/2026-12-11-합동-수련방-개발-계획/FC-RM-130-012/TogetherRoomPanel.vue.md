# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

수련방의 자리와 운영 버튼 사이에 활동 목록을 연결한다.

```vue
<template>
  <!-- ... 자리 목록 생략 -->
  <RoomActivityPanel v-if="room.directoryOnly" :room-id="room.id" :revision="media.rosterRevision" />
  <!-- ... 방장 운영 생략 -->
</template>
```
