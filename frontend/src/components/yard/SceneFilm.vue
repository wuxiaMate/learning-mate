<script setup>
/**
 * 반복 영상 배경 한 장면
 * - 부모 영역을 가득 채움
 * - 영상 재생이 막힌 브라우저(Safari, 저전력 모드)에서는 같은 장면의 움직이는 그림(WebP) 사용
 * - 준비되기 전에는 영상의 첫 장면인 정지 그림 표시
 */
import { onMounted, ref } from 'vue'
import { filmBlocked, playFilm } from '@/lib/motion'

defineProps({
  still: { type: String, required: true },
  film: { type: String, required: true },
  picture: { type: String, required: true },
})

const video = ref(null)
const playing = ref(false)
const pictureReady = ref(false)

onMounted(() => {
  if (video.value) void playFilm(video.value)
})
</script>

<template>
  <div class="scene-film">
    <img :src="still" alt="" decoding="sync" />
    <img
      v-if="filmBlocked"
      class="scene-motion"
      :class="{ shown: pictureReady }"
      :src="picture"
      alt=""
      @load="pictureReady = true"
    />
    <video
      v-else
      ref="video"
      class="scene-motion"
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
.scene-film > .scene-motion {
  opacity: 0;
}
.scene-film > .scene-motion.shown {
  opacity: 1;
}
</style>
