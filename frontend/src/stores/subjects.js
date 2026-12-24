import { defineStore } from 'pinia'
import { ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { createSubject, getSubjects, resolveSubject } from '@/api/subjects'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useTrainingStore } from '@/stores/training'

export const useSubjectStore = defineStore('subjects', () => {
  const auth = useAuthStore()
  const items = ref([])
  const loading = ref(false)
  const error = ref('')
  let owner
  let request = 0

  /**
   * 로컬에서 수련·계획이 가리키는 과목 표시 갱신
   * 1. 같은 조회 함수를 수련록과 진행 중 수련에 적용
   */
  function reconcile(lookup, findId) {
    useJournalStore().syncSubjectLinks(lookup, findId)
    useTrainingStore().syncSubjectLinks(lookup, findId)
  }

  /**
   * 서버가 저장한 사용자별 과목 목록 조회
   * 1. 계정 변경 시 이전 목록 제거
   * 2. 최신 요청만 반영하고 누락된 ID는 삭제로 처리
   * 3. 오류 시 기존 데이터를 보존하고 재시도 문구 표시
   */
  async function refresh() {
    const userId = auth.user?.id
    if (owner !== userId) {
      owner = userId
      items.value = []
    }
    const current = ++request
    error.value = ''
    if (!userId) {
      loading.value = false
      return
    }
    loading.value = true
    try {
      const subjects = await getSubjects()
      if (current !== request || userId !== auth.user?.id) return
      items.value = subjects
      const names = new Map(subjects.map(({ id, name }) => [id, name]))
      const ids = new Map(subjects.map(({ id, name }) => [name, id]))
      reconcile(
        (id) => names.get(id) ?? null,
        (name) => ids.get(name),
      )
    } catch (cause) {
      if (current === request && userId === auth.user?.id) {
        error.value = errorMessage(cause, '과목 목록을 불러오지 못했어요.')
      }
    } finally {
      if (current === request) loading.value = false
    }
  }

  /**
   * 입력한 과목의 ID 확보
   * 1. 빈 값과 자유 수련은 과목 없는 연결로 반환
   * 2. 나머지 입력은 서버에서 선택 또는 즉석 추가
   * 3. 응답한 과목을 선택지에 반영
   */
  async function link(rawName) {
    const name = rawName.trim()
    if (!name || name === FREE_TRAINING) return { subjectId: null, subject: '' }
    const userId = auth.user?.id
    const selected = owner === userId && items.value.find((item) => item.name === name)
    if (selected) return { subjectId: selected.id, subject: selected.name }
    const saved = await resolveSubject(name)
    if (userId !== auth.user?.id) throw new Error('사용자가 변경됐어요.')
    updateCached(saved.id, saved)
    return { subjectId: saved.id, subject: saved.name }
  }

  async function add(draft) {
    const userId = auth.user?.id
    const saved = await createSubject(draft)
    if (userId !== auth.user?.id) throw new Error('사용자가 변경됐어요.')
    updateCached(saved.id, saved)
    return saved
  }

  /**
   * 서버에서 완료한 변경을 현재 목록과 로컬 연결에 반영
   * 1. 대상 ID만 갱신하거나 삭제한 뒤 표시 순서 적용
   * 2. 같은 ID의 수련과 계획에만 이름 변경 또는 삭제 반영
   */
  function updateCached(id, subject) {
    const previousName = items.value.find((item) => item.id === id)?.name ?? subject?.name
    const remaining = items.value.filter((item) => item.id !== id)
    items.value = subject
      ? [...remaining, subject].sort((left, right) => left.sortOrder - right.sortOrder)
      : remaining
    reconcile(
      (existingId) => (existingId === id ? (subject?.name ?? null) : undefined),
      (name) => (name && name === previousName ? id : undefined),
    )
    if (loading.value) void refresh()
  }

  return { items, loading, error, refresh, link, add, updateCached }
})
