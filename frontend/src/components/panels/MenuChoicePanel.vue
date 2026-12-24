<script setup>
// 계획·자료실의 첫 화면: 메뉴에 담긴 두 화면 가운데 볼 것을 고른다.
import quest from '@/assets/icons/hwasan/quest.webp'
import record from '@/assets/icons/hwasan/record.webp'
import schedule from '@/assets/icons/hwasan/schedule.webp'
import story from '@/assets/icons/hwasan/story.webp'
import { PANEL_PROPS } from '@/lib/panel'
import { useYardStore } from '@/stores/yard'

const MENUS = {
  planner: [
    ['schedule', '일정', '주간 계획표', schedule],
    ['study-agent', '학습 에이전트', '시험 맞춤 계획', quest],
  ],
  library: [
    ['records', '수련록', '날짜별 수련 기록', record],
    ['study-materials', '학습 자료', '시험별 단원 자료', story],
  ],
}

const props = defineProps(PANEL_PROPS)
const yard = useYardStore()
</script>

<template>
  <div class="training-actions menu-actions">
    <button
      v-for="[name, label, description, image] in MENUS[props.name]"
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
