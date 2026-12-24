<script setup>
import { useYardStore } from '@/stores/yard'
import waterfall from '@/assets/yard/focus/waterfall-grotto.webp'
import pavilion from '@/assets/yard/focus/huashan-pavilion.webp'

const yard = useYardStore()
const modes = [
  ['prepare', '폐관 수련', '목표 시간 정하기', waterfall],
  ['breathing', '운기 조식', '시간 제한 없이', pavilion],
]
</script>

<template>
  <div class="training-actions">
    <button
      v-for="[name, label, description, image] in modes"
      :key="name"
      type="button"
      :data-open="name"
      :aria-label="label"
      :disabled="yard.trainingLookup"
      @click="yard.openPanel(name)"
    >
      <img :src="image" alt="" />
      <span
        ><strong>{{ label }}</strong
        ><small>{{ description }}</small></span
      >
    </button>
    <p v-if="yard.recoveryError" role="alert">{{ yard.recoveryError }}</p>
    <p v-else-if="yard.trainingLookup" role="status">진행 중인 수련을 확인하고 있어요.</p>
  </div>
</template>
