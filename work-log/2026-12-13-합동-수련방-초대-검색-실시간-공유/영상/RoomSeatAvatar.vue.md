# RoomSeatAvatar.vue

[원본 파일](../../../frontend/src/components/panels/RoomSeatAvatar.vue)

실제 영상이 오면 먼저 표시하고, 없으면 선택한 영물로 돌아간다. 오늘 아직 상태에서는 영물 위에 작은 책상 아이콘을 표시한다. 방 안에서 카메라 예시 그림이 실제 영상처럼 보이지 않도록 구분했다.

## 주요 구현

```vue
<script setup>
// 수정
// 실제 수련방에서 영상이 없을 때는 선택한 영물을 표시한다.
import { computed } from 'vue'
import cameraSeat from '@/assets/yard/camera-seat.svg'
import spiritFox from '@/assets/yard/spirit-fox.svg'

// 수정
const props = defineProps({
  display: { type: String, default: 'empty' },
// 수정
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
    <svg
      v-if="avatar === 'empty' || (state === 'idle' && !stream)"
      class="seat-desk"
      :class="{ 'seat-desk-badge': avatar !== 'empty' }"
      viewBox="0 0 64 48"
    >
      <path d="M38 6h10l3 9H35z" />
      <path d="M43 15v12" />
      <path d="M8 27h48M12 27v18M52 27v18" />
    </svg>
<!-- 기존 구현 생략 -->
</template>
```
