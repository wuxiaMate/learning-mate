# growth.js · 선언부-주석

[원본](../../../frontend/src/stores/growth.js) · [작업 기록](../README.md)

growth.js의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import client from '@/api/client'
import { growthStage } from '@/lib/growth'
import { useAuthStore } from './auth'

export const useGrowthStore = defineStore('growth', () => {
  const auth = useAuthStore()
  const summary = ref(null)
  const error = ref(false)
  const stage = computed(() => growthStage(summary.value?.innerPower ?? 0))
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

// 수정 · growth.js의 검증 또는 표시 흐름을 선언부에서 설명한다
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

  return { summary, stage, error, apply, refresh }
})
```
