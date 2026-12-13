# growth.js · FC-YD-100-003

[원본](../../../frontend/src/stores/growth.js) · [작업 기록](../README.md)

계정별 최신 버전만 유지하는 Pinia 저장소를 제공한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 추가 · 계정별 최신 버전만 유지하는 Pinia 저장소를 제공한다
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

  // 늦게 도착한 조회나 동시 수령 응답으로 새 잔액을 덮어쓰지 않는다.
  function apply(id, value) {
    if (!id || auth.user?.id !== id || !value) return
    if (!summary.value || value.version >= summary.value.version) {
      summary.value = value
      error.value = false
    }
  }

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
