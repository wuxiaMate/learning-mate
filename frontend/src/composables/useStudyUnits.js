import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { saveStudyCompletion } from '@/api/studyAgent'
import { loadStudyUnits } from '@/lib/studyCompletion'
import { studySubjects } from '@/lib/studyMaterial'
import { useAuthStore } from '@/stores/auth'

/** 시험의 과목별 단원과 진도. 목차와 과정 화면이 함께 쓴다. */
export function useStudyUnits(stage) {
  const owner = useAuthStore().user?.id
  const state = ref('loading')
  const loaded = ref([])
  const checking = ref(false)
  const checkError = ref('')
  // 완료를 누른 뒤에 늦게 도착한 목록이 방금 누른 표시를 되돌리지 않게 한다.
  let changes = 0
  let controller = null

  const subjects = computed(() => studySubjects(owner, stage, loaded.value))

  function mark(unitKey, part, done) {
    const unit = loaded.value
      .flatMap(({ units }) => units)
      .find((candidate) => candidate.unitKey === unitKey)
    unit.done = [...unit.done.filter((name) => name !== part), ...(done ? [part] : [])]
  }

  /** 1. 단원의 학습 자료(material)나 기출 문제(questions)를 완료로 표시하거나 취소, 저장하지 못하면 되돌림 */
  async function check({ unitKey }, part, done) {
    if (checking.value) return
    checking.value = true
    checkError.value = ''
    changes += 1
    mark(unitKey, part, done)
    try {
      await saveStudyCompletion(stage, unitKey, part, done)
    } catch (cause) {
      mark(unitKey, part, !done)
      checkError.value = errorMessage(cause, '완료 표시를 저장하지 못했어요. 다시 시도해 주세요.')
    } finally {
      checking.value = false
    }
  }

  async function load() {
    controller = new AbortController()
    const { signal } = controller
    state.value = 'loading'
    try {
      loaded.value = await loadStudyUnits(owner, stage, signal)
      state.value = 'ready'
    } catch {
      if (!signal.aborted) state.value = 'failed'
    }
  }

  /** 1. 다른 탭이나 기기에서 완료한 표시를 이 탭으로 돌아왔을 때 다시 읽음, 실패하면 보던 내용 유지 */
  async function refresh() {
    if (document.hidden || state.value !== 'ready' || checking.value) return
    const before = changes
    try {
      const latest = await loadStudyUnits(owner, stage, controller.signal)
      if (before === changes) loaded.value = latest
    } catch {
      // 다음에 돌아왔을 때 다시 읽는다.
    }
  }

  onMounted(() => {
    document.addEventListener('visibilitychange', refresh)
    void load()
  })
  onBeforeUnmount(() => {
    document.removeEventListener('visibilitychange', refresh)
    controller?.abort()
  })

  return { state, subjects, checking, checkError, check, load }
}
