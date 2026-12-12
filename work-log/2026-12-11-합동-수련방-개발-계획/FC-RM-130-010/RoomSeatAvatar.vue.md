# RoomSeatAvatar.vue

[원본 파일](../../../frontend/src/components/panels/RoomSeatAvatar.vue)

카메라 스트림을 자리의 실제 영상 요소에 연결한다.

```vue
<template>
  <span class="seat-avatar" :class="[`seat-${display}`, `seat-${state}`]" aria-hidden="true">
    <!-- 추가 -->
    <video v-if="stream" class="seat-camera" :srcObject="stream" autoplay muted playsinline />
    <!-- ... 카메라 자리, 영물, 빈 의자 생략 -->
  </span>
</template>
```
