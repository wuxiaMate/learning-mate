<script setup>
/**
 * 한국 시각에 맞춰 바뀌는 배경
 * - 연무장 홈과 운기 조식이 같은 시간대(새벽·낮·저녁·밤) 기준 사용
 * - 현재 시간대의 그림과 영상만 불러오고, 시간대가 바뀌면 서서히 교체
 */
import { onBeforeUnmount, onMounted, ref } from 'vue'
import SceneFilm from '@/components/yard/SceneFilm.vue'
import { dayPeriod, MINUTE } from '@/lib/dates'

const props = defineProps({
  // { dawn, day, evening, night } 시간대별 { still, film, picture }
  scenes: { type: Object, required: true },
})

const period = ref(dayPeriod())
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
  still.src = props.scenes[next].still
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
  <div>
    <Transition name="timed-scene">
      <SceneFilm :key="period" :data-period="period" v-bind="scenes[period]" />
    </Transition>
  </div>
</template>

<style scoped>
/* 이전 장면을 그대로 둔 채 새 장면을 위에서 서서히 드러내 바탕색이 비치지 않게 한다. */
.timed-scene-enter-active {
  z-index: 1;
  transition: opacity 2.4s ease-in-out;
}
.timed-scene-leave-active {
  transition: opacity 2.4s step-end;
}
.timed-scene-enter-from,
.timed-scene-leave-to {
  opacity: 0;
}
@media (prefers-reduced-motion: reduce) {
  .timed-scene-enter-active,
  .timed-scene-leave-active {
    transition: none;
  }
}
</style>
