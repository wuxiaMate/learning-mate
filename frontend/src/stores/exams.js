import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { getExams } from '@/api/exams'
import { useAuthStore } from '@/stores/auth'

export const useExamStore = defineStore('exams', () => {
  const auth = useAuthStore()
  const owner = ref()
  const cached = ref([])
  const items = computed(() => (owner.value === auth.user?.id ? cached.value : []))
  // 학습 도우미에서 추가한 시험. 과목 관리에서 추가한 시험은 학습 도우미와 학습 자료 화면에 나오지 않는다.
  const studyItems = computed(() => items.value.filter((exam) => exam.studyAgent))
  const loading = ref(false)
  const error = ref('')
  let request = 0

  /**
   * 내 시험 목록 조회
   * 1. 사용자별 목록을 초기화하고 최신 요청의 결과만 반영
   * 2. 오류 발생 시 기존 데이터 보존 및 재시도 안내
   */
  async function refresh() {
    const userId = auth.user?.id
    if (owner.value !== userId) {
      cached.value = []
      owner.value = userId
    }
    const current = ++request
    error.value = ''
    loading.value = Boolean(userId)
    if (!userId) return
    try {
      const exams = await getExams()
      if (current === request && userId === auth.user?.id) cached.value = exams
    } catch (cause) {
      if (current === request && userId === auth.user?.id) {
        error.value = errorMessage(cause, '시험 목록을 불러오지 못했어요.')
      }
    } finally {
      if (current === request) loading.value = false
    }
  }

  /**
   * 서버에서 완료한 등록·수정·삭제 반영
   * 1. 같은 계정의 시험만 갱신
   * 2. 조회가 진행 중이면 변경 이후 기준으로 다시 조회
   */
  function updateCached(userId, id, exam) {
    if (auth.user?.id !== userId) return
    const remaining = items.value.filter((entry) => entry.id !== id)
    cached.value = exam ? [...remaining, exam] : remaining
    owner.value = userId
    if (loading.value) void refresh()
  }

  return { items, studyItems, loading, error, refresh, updateCached }
})
