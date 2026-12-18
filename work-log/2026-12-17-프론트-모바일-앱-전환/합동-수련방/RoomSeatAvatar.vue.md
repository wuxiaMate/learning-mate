# 좌석별 영상과 상태 표시

[원본 frontend/src/components/panels/RoomSeatAvatar.vue](../../../frontend/src/components/panels/RoomSeatAvatar.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

실시간 영상은 그대로 재생하고 카메라, 영물, 책, 시계 표시는 PNG를 사용한다.

## 핵심 코드

```vue
<!-- 수정 · 좌석별 영상과 상태 표시 -->
<script setup>
// 실제 수련방에서 영상이 없을 때는 선택한 영물을 표시한다.
import { computed } from 'vue'
import cameraSeat from '@/assets/icons/video_camera.png'
import spiritFox from '@/assets/yard/spirit-fox.png'

const props = defineProps({
  display: { type: String, default: 'empty' },
  preview: { type: Boolean, default: true },
  look: { type: String, default: 'white' },
  stream: { type: Object, default: null },
  state: { type: String, default: 'studying' },
})

const avatar = computed(() => {
  if (props.stream) return 'camera'
  if (props.display === 'camera' && !props.preview) return 'pet'
  return props.display
})
</script>

<template>
  <span class="seat-avatar" :class="[`seat-${avatar}`, `seat-${state}`]" aria-hidden="true">
    <video v-if="stream" class="seat-camera" :srcObject="stream" autoplay muted playsinline />
    <img v-else-if="avatar === 'camera'" class="seat-camera" :src="cameraSeat" alt="" />
    <img
      v-else-if="avatar === 'pet'"
      class="seat-pet"
      :class="`pet-${look}`"
      :src="spiritFox"
      alt=""
    />
    <img
      v-if="avatar === 'empty' || (state === 'idle' && !stream)"
      class="seat-desk"
      :class="{ 'seat-desk-badge': avatar !== 'empty' }"
      src="@/assets/icons/books.png"
      alt=""
    />
    <span v-if="stream" class="seat-live">● 카메라</span>
    <img v-if="state === 'away'" class="seat-clock" src="@/assets/icons/alarm_clock.png" alt="" />
  </span>
</template>
```
