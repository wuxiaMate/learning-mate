import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { deletePlan, getSchedule } from '@/api/plans'
import { dateRange, startOfWeek } from '@/lib/dates'
import { planFromResponse, slotOnDate } from '@/lib/plans'
import { useJournalStore } from '@/stores/journal'

/**
 * 주간 일정 조회와 삭제 반영
 * 1. 기준 날짜가 속한 월~일 범위 계산, 주가 바뀌면 기존 목록을 비우고 다시 조회
 * 2. 서버 계획·계획 없는 수련과 아직 서버에 없는 로컬 수련 기록을 한 목록으로 병합
 * 3. 이전 요청은 새 요청 시작 또는 화면 해제 시 중단
 * 4. 조회 실패 시 안내 문구 저장, 중단된 요청의 결과는 무시
 */
export function useWeekSchedule(date) {
  const journal = useJournalStore()
  const plans = ref([])
  const unplanned = ref([])
  const loading = ref(false)
  const error = ref('')
  let request
  let active = true

  const dates = computed(() => dateRange(startOfWeek(date.value), 7))
  const localUnplanned = computed(() =>
    journal.records.flatMap((record, index) => {
      const endedAt = record.events?.at(-1)?.time
      if (record.planId || !Number.isFinite(endedAt) || endedAt <= record.startedAt) return []
      return [
        {
          id: `local-${index}`,
          name: record.name,
          startsAt: new Date(record.startedAt).toISOString(),
          endsAt: new Date(endedAt).toISOString(),
          focusSeconds: record.duration / 1000,
          unplanned: true,
        },
      ]
    }),
  )
  const blocks = computed(() => [...plans.value, ...unplanned.value, ...localUnplanned.value])

  async function refresh(clear = false) {
    request?.abort()
    const controller = new AbortController()
    request = controller
    if (clear) {
      plans.value = []
      unplanned.value = []
    }
    loading.value = true
    error.value = ''
    try {
      const data = await getSchedule(dates.value[0], dates.value.at(-1), controller.signal)
      if (controller.signal.aborted) return
      plans.value = data.plans.map(({ plan, ...info }) => ({ ...planFromResponse(plan), ...info }))
      unplanned.value = data.unplannedSessions.map((session) => ({
        ...session,
        name: session.title,
        startsAt: session.startedAt,
        endsAt: session.endedAt,
        unplanned: true,
      }))
    } catch (cause) {
      if (!controller.signal.aborted) error.value = errorMessage(cause, '일정을 불러오지 못했어요.')
    } finally {
      if (!controller.signal.aborted) loading.value = false
    }
  }

  watch(
    () => dates.value[0],
    () => refresh(true),
    { immediate: true },
  )

  onBeforeUnmount(() => {
    active = false
    request?.abort()
  })

  /**
   * 하루 단위 일정 조각 목록
   * 1. 각 일정에서 해당 날짜에 걸친 구간(분 단위 시작·끝) 계산
   * 2. 해당 날짜와 겹치지 않는 일정 제외 후 시작 시각 순 정렬
   */
  function entriesOn(day) {
    return blocks.value
      .map((item) => {
        const slot = slotOnDate(item.startsAt, item.endsAt, day)
        return slot ? { item, ...slot } : null
      })
      .filter(Boolean)
      .sort((left, right) => left.start - right.start)
  }

  /**
   * 계획 삭제 후 목록 반영
   * 1. 서버 삭제 응답의 삭제 id 목록 수신, 화면 해제 후 응답이면 종료
   * 2. 삭제 id 제거, 이후 반복 삭제면 같은 반복의 남은 회차에 반복 중단 표시
   * 3. 삭제 결과(삭제 id, 반복 삭제 여부) 반환 후 주간 일정 재조회
   */
  async function removePlan(target) {
    const removedIds = new Set(await deletePlan(target))
    if (!active) return null
    const deletingSeries = Boolean(target.afterPlanId)
    const inDeletedSeries = (plan) => deletingSeries && plan?.seriesId === target.id
    plans.value = plans.value
      .filter((plan) => !removedIds.has(plan.id))
      .map((plan) => (inDeletedSeries(plan) ? { ...plan, seriesStopped: true } : plan))
    void refresh()
    return { removedIds, deletingSeries, inDeletedSeries }
  }

  return { dates, plans, blocks, loading, error, refresh, entriesOn, removePlan }
}
