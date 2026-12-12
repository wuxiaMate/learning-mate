<script setup>
// 실제 수련방에서 영상이 없을 때는 선택한 영물을 표시한다.
import { computed } from 'vue'
import cameraSeat from '@/assets/yard/camera-seat.svg'
import spiritFox from '@/assets/yard/spirit-fox.svg'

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
    <span v-if="stream" class="seat-live">● 카메라</span>
    <svg v-if="state === 'away'" class="seat-clock" viewBox="0 0 20 20">
      <circle cx="10" cy="10" r="8" />
      <path d="M10 5v5l3 2" />
    </svg>
  </span>
</template>
