import { computed, onMounted, ref, watch } from 'vue'
import { createExam, getExams } from '@/api/exams'
import { getInformationExams } from '@/api/studyAgent'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'

/** 정보처리기사 필기(1)·실기(2)의 시험일 후보와 내 시험 등록 */
export function useInformationExam(stage, today) {
  const auth = useAuthStore()
  const exams = useExamStore()
  const name = computed(() => '정보처리기사 ' + (stage.value === 1 ? '필기' : '실기'))
  const periods = ref([])
  const loading = ref(false)
  const unavailable = ref(false)
  const date = ref('')
  const manual = ref(false)

  const options = computed(() => {
    const dates = new Map()
    for (const exam of exams.items) {
      if (exam.name === name.value && exam.examDate > today) dates.set(exam.examDate, '내 시험')
    }
    for (const period of periods.value) {
      if (period.stage !== stage.value || period.start <= today || dates.has(period.start)) continue
      const end = period.end !== period.start ? ' ~ ' + period.end : ''
      dates.set(period.start, end + ' · ' + period.round)
    }
    return [...dates].sort(([a], [b]) => a.localeCompare(b))
  })

  const saved = computed(() =>
    exams.items.find((exam) => exam.name === name.value && exam.examDate === date.value),
  )

  onMounted(async () => {
    void exams.refresh()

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
  watch(stage, () => {
    date.value = ''
    manual.value = false
  })

  /** 1. 같은 이름과 날짜의 내 시험이 있으면 그대로 쓰고 없으면 등록 */
  async function register(signal) {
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
    return exam
  }

  return { options, date, loading, unavailable, manual, saved, register }
}
