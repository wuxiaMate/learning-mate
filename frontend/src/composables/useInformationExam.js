import { computed, ref, watch } from 'vue'
import { createExam, getExams } from '@/api/exams'
import { getInformationExams } from '@/api/studyAgent'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'

export function useInformationExam(answers, today) {
  const auth = useAuthStore()
  const exams = useExamStore()
  const active = computed(() => answers.targetCode === '1320')
  const name = computed(() => '정보처리기사 ' + (answers.stage === 1 ? '필기' : '실기'))
  const periods = ref([])
  const loading = ref(false)
  const unavailable = ref(false)
  const mode = ref('')
  const date = ref('')
  const saved = ref(null)
  const manual = ref(false)

  const options = computed(() => {
    const dates = new Map()
    for (const exam of exams.items) {
      if (exam.name === name.value && exam.examDate > today) dates.set(exam.examDate, '내 시험')
    }
    for (const period of periods.value) {
      if (period.stage !== answers.stage || period.start <= today) continue
      const end = period.end !== period.start ? ' ~ ' + period.end : ''
      dates.set(period.start, end + ' · ' + period.round)
    }
    return [...dates].sort(([a], [b]) => a.localeCompare(b))
  })

  watch(active, async (enabled) => {
    if (!enabled || loading.value) return
    loading.value = true
    try {
      const result = await getInformationExams()
      periods.value = result.periods
      unavailable.value = result.unavailable
    } catch {
      unavailable.value = true
    } finally {
      loading.value = false
    }
  })
  watch([active, () => answers.stage], () => {
    mode.value = ''
    date.value = ''
    saved.value = null
    manual.value = false
  })

  async function register(signal) {
    saved.value = null
    if (!active.value || !date.value) return
    const owner = auth.user?.id
    const examDate = date.value
    const options = { signal, timeout: 10000 }
    const existing = (await getExams(options)).find(
      (item) => item.name === name.value && item.examDate === examDate,
    )
    if (signal.aborted || auth.user?.id !== owner) throw new Error()
    const exam =
      existing ?? (await createExam({ name: name.value, examDate, subjectIds: [] }, options))
    if (signal.aborted || auth.user?.id !== owner || !exam?.id) throw new Error()
    exams.updateCached(owner, exam.id, exam)
    saved.value = exam
  }

  return { active, options, mode, date, saved, loading, unavailable, manual, register }
}
