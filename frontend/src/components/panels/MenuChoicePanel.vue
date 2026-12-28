<script setup>
// 기록의 첫 화면: 수련록과 통계 가운데 볼 것을 고른다.
import record from '@/assets/icons/hwasan/record.webp'
import stats from '@/assets/icons/hwasan/stats.webp'
import { PANEL_PROPS } from '@/lib/panel'
import { useYardStore } from '@/stores/yard'

const MENU = [
  ['records', '수련록', '일정과 수련 기록', record],
  ['stats', '통계', '기간별 순공', stats],
]

defineProps(PANEL_PROPS)
const yard = useYardStore()
</script>

<template>
  <div class="training-actions menu-actions">
    <button
      v-for="[name, label, description, image] in MENU"
      :key="name"
      type="button"
      :data-open="name"
      @click="yard.openPanel(name)"
    >
      <img :src="image" alt="" />
      <span
        ><strong>{{ label }}</strong
        ><small>{{ description }}</small></span
      >
    </button>
  </div>
</template>

<style scoped>
/* 풍경 사진 대신 아이콘을 쓰므로 자르지 않고 글자 위에 둔다. */
.menu-actions button img {
  position: absolute;
  inset: 7% 0 auto;
  width: 56%;
  height: auto;
  margin-inline: auto;
  object-fit: contain;
}
</style>
