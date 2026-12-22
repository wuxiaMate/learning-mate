import { computed, onBeforeUnmount, ref, watch } from 'vue'

// 전각 문까지 다가가거나 물러나는 시간. 화면에는 --gate-time으로 전달
const GATE_TIME = 520

/**
 * 배경 속 전각으로 합동 수련방 드나들기
 * - 'entering' 문으로 다가가는 중 → 'inside' 창이 열린 상태 → 'leaving' 마당으로 물러나는 중 → null
 */
export function useRoomGate(yard, training) {
  const phase = ref(null)
  let timer

  const gateClass = computed(() => ({
    'gate-near': phase.value === 'entering' || phase.value === 'inside',
    'gate-moving': phase.value === 'entering' || phase.value === 'leaving',
  }))

  /**
   * 전각 누르기
   * 1. 이미 드나드는 중이면 무시
   * 2. 동작 줄이기 설정이면 전환 없이 바로 창 열기
   * 3. 문까지 다가간 뒤 창 열기, 그 사이 다른 창이 열렸으면 그 창 유지
   */
  function enter() {
    if (phase.value) return
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      yard.openPanel('together')
      return
    }
    phase.value = 'entering'
    timer = setTimeout(() => {
      phase.value = 'inside'
      if (!yard.panel.open) yard.openPanel('together')
    }, GATE_TIME)
  }

  /**
   * 창이 닫힌 뒤 마당으로 돌아오기
   * 1. 전각으로 들어간 상태가 아니면 무시
   * 2. 수련 풍경으로 넘어갔으면 전환 없이 종료
   * 3. 마당으로 물러난 뒤 종료
   */
  function leave() {
    if (phase.value !== 'inside') return
    if (training.sceneActive) {
      phase.value = null
      return
    }
    phase.value = 'leaving'
    timer = setTimeout(() => {
      phase.value = null
    }, GATE_TIME)
  }

  watch(
    () => yard.panel.open,
    (open) => {
      if (!open) leave()
    },
  )

  onBeforeUnmount(() => clearTimeout(timer))

  return { phase, gateClass, gateTime: `${GATE_TIME}ms`, enter }
}
