# 퀘스트 패널의 로컬 진행도

[원본 파일](../../../frontend/src/components/panels/QuestPanel.vue) · [개발 계획](../기능별-개발-계획.md) · [확정 정책](../결정사항.md)

계획 완료 수를 제거하고 인정 회차에만 오늘 순공과 하루 목표를 적용한다. 오전 9시 미만, 오후 9시 이상을 한국 시각으로 판정한다. 임시 수령 상태와 날짜별 추첨은 조회·수령 API 연결 때 교체한다.

```vue
<script setup>
import { computed, ref } from 'vue'
import { MINUTE, startOfWeek } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  DAILY_COUNT,
  DAILY_QUESTS,
  WEEKLY_COUNT,
  WEEKLY_QUESTS,
  pickQuests,
  questProgress,
  questValue,
  questWeekRecords,
} from '@/lib/quests'
import { useJournalStore } from '@/stores/journal'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const tab = ref('daily')
const claimed = ref(new Set())
const today = journal.focusToday()
const weekStart = startOfWeek(today)

// 퀘스트 전용 최소 순공과 종료일을 적용하고 일반 순공 통계는 그대로 둔다.
// 수정 — 회차·종료일·시간대 조건
const metrics = computed(() => {
  const week = questWeekRecords(journal.records, today)
  const todays = week.filter((record) => record.day === today)
  const minutes = (entries) => Math.floor(journal.totalDuration(entries) / MINUTE)
  const days = new Set(week.map((record) => record.day))
  const goal = journal.goalForDate(today)
  return {
    todayMinutes: minutes(todays),
    todaySessions: todays.filter((record) => record.target !== null).length,
    todayBreathing: todays.filter((record) => record.target === null).length,
    todayNotes: todays.filter((record) => record.note?.trim()).length,
    todayMorning: todays.some((record) => record.time < '09:00') ? 1 : 0,
    todayGoal: goal !== null && minutes(todays) >= goal ? 1 : 0,
    weekMinutes: minutes(week),
    weekDays: days.size,
    weekSessions: week.filter((record) => record.target !== null).length,
    weekMorning: week.filter((record) => record.time < '09:00').length,
    weekNight: week.filter((record) => record.time >= '21:00').length,
    weekSubjects: new Set(week.map((record) => record.subject)).size,
    weekLong60: week.filter((record) => record.duration >= 60 * MINUTE).length,
    weekLong90: week.filter((record) => record.duration >= 90 * MINUTE).length,
    weekExamSessions: week.filter((record) => record.exam).length,
  }
})
// ... 기존 추첨과 표시 생략
</script>
```
