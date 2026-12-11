<script setup>
// 합동 수련방 자리 모습: 카메라 영상(예시 그림) 또는 영물, 비어 있으면 책상
import cameraSeat from '@/assets/yard/camera-seat.svg'
import spiritFox from '@/assets/yard/spirit-fox.svg'

defineProps({
  display: { type: String, default: 'empty' },
  look: { type: String, default: 'white' },
  stream: { type: Object, default: null },
  state: { type: String, default: 'studying' },
})
</script>

<template>
  <span class="seat-avatar" :class="[`seat-${display}`, `seat-${state}`]" aria-hidden="true">
    <video v-if="stream" class="seat-camera" :srcObject="stream" autoplay muted playsinline />
    <img v-else-if="display === 'camera'" class="seat-camera" :src="cameraSeat" alt="" />
    <img
      v-else-if="display === 'pet'"
      class="seat-pet"
      :class="`pet-${look}`"
      :src="spiritFox"
      alt=""
    />
    <svg v-else class="seat-desk" viewBox="0 0 64 48">
      <path d="M38 6h10l3 9H35z" />
      <path d="M43 15v12" />
      <path d="M8 27h48M12 27v18M52 27v18" />
    </svg>
    <span v-if="stream" class="seat-live">● 카메라</span>
    <svg v-if="state === 'away'" class="seat-clock" viewBox="0 0 20 20">
      <circle cx="10" cy="10" r="8" />
      <path d="M10 5v5l3 2" />
    </svg>
  </span>
</template>
