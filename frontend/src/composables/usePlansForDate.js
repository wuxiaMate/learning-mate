import { ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { getSchedule } from '@/api/plans'
import { planFromResponse } from '@/lib/plans'

export function usePlansForDate(date) {
  const plans = ref([])
  const loading = ref(false)
  const error = ref('')
  const retry = ref(0)

  watch(
    [date, retry],
    async ([day], _, onCleanup) => {
      plans.value = []
      error.value = ''
      loading.value = Boolean(day)
      if (!day) return

      const request = new AbortController()
      onCleanup(() => request.abort())
      try {
        const data = await getSchedule(day, day, request.signal)
        if (request.signal.aborted) return
        plans.value = data.plans
          .map(({ plan, ...info }) => ({ ...planFromResponse(plan), ...info }))
          .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt))
      } catch (cause) {
        if (!request.signal.aborted) error.value = errorMessage(cause, '계획을 불러오지 못했어요.')
      } finally {
        if (!request.signal.aborted) loading.value = false
      }
    },
    { immediate: true },
  )

  return { plans, loading, error, refresh: () => (retry.value += 1) }
}
