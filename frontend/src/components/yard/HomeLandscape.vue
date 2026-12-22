<script setup>
/**
 * 연무장 홈 배경
 * - 한국 시각에 맞는 새벽·낮·저녁·밤 영상 반복, 현재 시간대 파일만 불러옴
 * - 영상 준비 전, 재생 불가 브라우저, 동작 줄이기 설정에서는 같은 장면의 정지 그림 표시
 */
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { homeScenes } from '@/lib/assets'
import { dayPeriod, MINUTE } from '@/lib/dates'

const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

const period = ref(dayPeriod())
const playing = ref(null)
let timer
let mounted = true

/**
 * 시간대 맞추기
 * 1. 다음 정각 분에 다시 확인하도록 예약
 * 2. 시간대가 그대로면 유지
 * 3. 바뀌었으면 새 정지 그림을 먼저 불러온 뒤 교체, 불러오기에 실패하면 다음 확인 때 재시도
 */
async function syncPeriod() {
  clearTimeout(timer)
  timer = setTimeout(syncPeriod, MINUTE - (Date.now() % MINUTE))
  const next = dayPeriod()
  if (next === period.value) return
  const still = new Image()
  still.src = homeScenes[next].still
  try {
    await still.decode()
  } catch {
    return
  }
  if (mounted && next === dayPeriod()) period.value = next
}

/** 백그라운드에서 돌아오면 늦어진 예약을 기다리지 않고 바로 확인한다. */
function onVisibilityChange() {
  if (!document.hidden) void syncPeriod()
}

onMounted(() => {
  void syncPeriod()
  document.addEventListener('visibilitychange', onVisibilityChange)
})

onBeforeUnmount(() => {
  mounted = false
  clearTimeout(timer)
  document.removeEventListener('visibilitychange', onVisibilityChange)
})
</script>

<template>
  <div class="world" aria-hidden="true">
    <Transition name="home-scene">
      <div :key="period" class="home-scene" :data-period="period">
        <img :src="homeScenes[period].still" alt="" decoding="sync" />
        <video
          v-if="!reducedMotion"
          :class="{ shown: playing === period }"
          :src="homeScenes[period].film"
          autoplay
          loop
          muted
          playsinline
          disablepictureinpicture
          tabindex="-1"
          @playing="playing = $event.target.parentElement.dataset.period"
        ></video>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.home-scene > * {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
}
.home-scene > video {
  opacity: 0;
}
.home-scene > video.shown {
  opacity: 1;
}
/* 이전 장면을 그대로 둔 채 새 장면을 위에서 서서히 드러내 바탕색이 비치지 않게 한다. */
.home-scene-enter-active {
  z-index: 1;
  transition: opacity 2.4s ease-in-out;
}
.home-scene-leave-active {
  transition: opacity 2.4s step-end;
}
.home-scene-enter-from,
.home-scene-leave-to {
  opacity: 0;
}
@media (prefers-reduced-motion: reduce) {
  .home-scene-enter-active,
  .home-scene-leave-active {
    transition: none;
  }
}
</style>
