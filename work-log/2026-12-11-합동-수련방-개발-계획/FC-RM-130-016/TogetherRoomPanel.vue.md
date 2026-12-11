# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

영상 끄기 버튼을 현재 자리 표시까지 정리하는 동작에 연결한다.

```vue
<template>
  <!-- ... 영상과 자리 생략 -->
  <button v-if="media.roomId === room.id && media.localStream" class="quiet-button" type="button" @click="rooms.stopSharing">
    영상 끄기
  </button>
</template>
```
