import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import client from '@/api/client'
import { appearanceStage, growthStage } from '@/lib/growth'
import { useAuthStore } from './auth'

export const useGrowthStore = defineStore('growth', () => {
  const auth = useAuthStore()
  const summary = ref(null)
  const error = ref(false)
  const stage = computed(() => growthStage(summary.value?.innerPower ?? 0))
  // 회원이 고른 외형. 초상·연무장·성장 창의 인물 그림은 모두 이 값을 쓴다.
  const look = computed(() => appearanceStage(stage.value, summary.value?.appearance))
  let request = 0

  watch(
    () => auth.user?.id,
    () => {
      request++
      summary.value = null
      error.value = false
    },
    { flush: 'sync' },
  )

  /**
   * 1. 회원 식별자가 일치하고 최신 버전인 성장 정보만 반영
   */
  function apply(id, value) {
    if (!id || auth.user?.id !== id || !value) return
    if (!summary.value || value.version >= summary.value.version) {
      summary.value = value
      error.value = false
    }
  }

  /**
   * 1. 로그인 회원 성장 조회, 이전 요청 응답 폐기
   * 2. 최신 요청 실패 시 재시도 상태 표시
   */
  async function refresh() {
    const id = auth.user?.id
    if (!id) return
    const sequence = ++request
    try {
      const { data } = await client.get('/growth')
      if (sequence === request) apply(id, data.data)
    } catch {
      if (sequence === request) error.value = true
    }
  }

  /**
   * 인물 외형 변경
   * 1. 고른 경지를 서버에 저장하고 변경된 성장 정보 반영
   * 2. 진행 중이던 조회 응답은 이전 외형일 수 있어 폐기
   * 3. 실패하면 오류를 호출한 화면으로 전달
   */
  async function changeAppearance(code) {
    const id = auth.user?.id
    const { data } = await client.patch('/growth/appearance', { appearance: code })
    request++
    apply(id, data.data)
  }

  return { summary, stage, look, error, apply, refresh, changeAppearance }
})
