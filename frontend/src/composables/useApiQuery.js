import { ref, shallowRef, watch } from 'vue'
import { errorMessage } from '@/api/errors'

/**
 * 1. 조회 키 변경 또는 재시도 시 요청 시작, 직전 요청은 취소
 * 2. 취소되지 않은 요청만 데이터와 로딩 상태에 반영
 * 3. 활성 요청 실패 시 오류 메시지 반환, 이전 응답 데이터는 유지
 */
export function useApiQuery(source, load, message) {
  const data = shallowRef(null)
  const loading = ref(false)
  const error = ref('')
  const attempt = ref(0)

  watch(
    [source, attempt],
    async ([query], _, onCleanup) => {
      const request = new AbortController()
      onCleanup(() => request.abort())
      error.value = ''
      loading.value = true
      try {
        const result = await load(query, request.signal)
        if (!request.signal.aborted) data.value = result
      } catch (cause) {
        if (!request.signal.aborted) error.value = errorMessage(cause, message)
      } finally {
        if (!request.signal.aborted) loading.value = false
      }
    },
    { immediate: true },
  )

  return { data, loading, error, refresh: () => (attempt.value += 1) }
}
