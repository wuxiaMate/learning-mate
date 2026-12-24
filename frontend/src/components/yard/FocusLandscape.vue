<script setup>
/**
 * 폐관 수련·운기 조식 풍경
 * - 매화나무 아래: 홈과 같은 한국 시각 기준의 시간대별 영상
 * - 폐관 동굴: 물방울이 떨어지는 동굴 영상
 * - 나머지 장소: 정지 풍경
 */
import SceneFilm from '@/components/yard/SceneFilm.vue'
import TimedScene from '@/components/yard/TimedScene.vue'
import { caveScene, placeImages, plumScenes } from '@/lib/assets'

defineProps({
  place: { type: String, required: true },
})
</script>

<template>
  <div class="focus-landscape" :data-place="place" aria-hidden="true">
    <TimedScene v-if="place === 'plum'" :scenes="plumScenes" />
    <SceneFilm v-else-if="place === 'cave'" v-bind="caveScene" />
    <img v-else :src="placeImages[place]" alt="" />
  </div>
</template>
