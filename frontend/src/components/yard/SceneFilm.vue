<script setup>
/**
 * 반복 영상 배경 한 장면
 * - 부모 영역을 가득 채움
 * - 영상 준비 전, 재생 불가 브라우저, 동작 줄이기 설정에서는 영상의 첫 장면인 정지 그림 표시
 */
import { ref } from 'vue'

defineProps({
  still: { type: String, required: true },
  film: { type: String, required: true },
})

const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
const playing = ref(false)
</script>

<template>
  <div class="scene-film">
    <img :src="still" alt="" decoding="sync" />
    <video
      v-if="!reducedMotion"
      :class="{ shown: playing }"
      :src="film"
      autoplay
      loop
      muted
      playsinline
      disablepictureinpicture
      tabindex="-1"
      @playing="playing = true"
    ></video>
  </div>
</template>

<style scoped>
.scene-film,
.scene-film > * {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
}
.scene-film > * {
  object-fit: cover;
}
.scene-film > video {
  opacity: 0;
}
.scene-film > video.shown {
  opacity: 1;
}
</style>
