<script setup>
// 수련방 자리 그림: 방에 있으면 백여우, 방에 없는 멤버는 여우 실루엣, 멤버가 없는 빈자리는 방석
import { computed } from 'vue'
import whiteFox from '@/assets/images/characters/sobaek/seat-fox.webp'
import foxSilhouette from '@/assets/images/characters/sobaek/seat-fox-silhouette.webp'
import emptySeat from '@/assets/images/room/seat-empty.webp'

const props = defineProps({
  // studying·away·idle·disconnecting(방 안) | online·offline(방에 없는 멤버) | empty(빈자리)
  state: { type: String, default: 'empty' },
})

const look = computed(() => {
  if (props.state === 'empty') return 'empty'
  return ['online', 'offline'].includes(props.state) ? 'silhouette' : 'pet'
})
</script>

<template>
  <span class="seat-avatar" :class="[`seat-${look}`, `seat-${state}`]" aria-hidden="true">
    <img v-if="look === 'pet'" class="seat-pet" :src="whiteFox" alt="" />
    <img v-else-if="look === 'silhouette'" class="seat-pet" :src="foxSilhouette" alt="" />
    <img v-else class="seat-cushion" :src="emptySeat" alt="" />
    <img v-if="state === 'idle'" class="seat-desk-badge" src="@/assets/icons/books.png" alt="" />
    <img v-if="state === 'away'" class="seat-clock" src="@/assets/icons/alarm_clock.png" alt="" />
  </span>
</template>
