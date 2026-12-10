<script setup>
import { computed, ref } from 'vue'
import { MINUTE, shiftDate, startOfWeek } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import {
  DAILY_COUNT,
  DAILY_QUESTS,
  WEEKLY_COUNT,
  WEEKLY_QUESTS,
  pickQuests,
  questProgress,
  questValue,
} from '@/lib/quests'
import { useJournalStore } from '@/stores/journal'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const tab = ref('daily')
const claimed = ref(new Set())
const today = journal.focusToday()
const weekStart = startOfWeek(today)

/**
 * 퀘스트 지표 계산
 * 1. 수련록 기록을 오늘·이번 주로 나눠 순공, 회차, 아침·밤 수련, 과목 수 집계
 * 2. 오늘 계획 완료 수와 하루 목표 달성 여부 반영
 * 3. 아직 기록하지 않는 지표(합동 수련, 타임랩스 등)는 0
 */
const metrics = computed(() => {
  const overview = journal.overview()
  const week = journal.weekRecords(today)
  const todays = week.filter((record) => journal.recordDate(record) === today)
  const hour = (record) => Number(new Date(record.startedAt).getHours())
  const minutes = (entries) => Math.floor(journal.totalDuration(entries) / MINUTE)
  const days = new Set(week.map((record) => journal.recordDate(record)))
  return {
    todayMinutes: Math.floor(overview.duration / MINUTE),
    todaySessions: todays.filter((record) => record.target !== null).length,
    todayBreathing: todays.filter((record) => record.target === null).length,
    todayPlans: journal.dayPlans(today).filter((plan) => plan.completed).length,
    todayNotes: todays.filter((record) => record.note).length,
    todayMorning: todays.some((record) => hour(record) < 9) ? 1 : 0,
    todayGoal: overview.goal !== null && overview.duration >= overview.goal ? 1 : 0,
    weekMinutes: minutes(week),
    weekDays: days.size,
    weekSessions: week.filter((record) => record.target !== null).length,
    weekMorning: week.filter((record) => hour(record) < 9).length,
    weekNight: week.filter((record) => hour(record) >= 22).length,
    weekSubjects: new Set(week.map((record) => record.subject)).size,
    weekLong60: week.filter((record) => record.duration >= 60 * MINUTE).length,
    weekLong90: week.filter((record) => record.duration >= 90 * MINUTE).length,
    weekExamSessions: week.filter((record) => record.exam).length,
    weekPlans: Array.from({ length: 7 }, (_, day) => shiftDate(weekStart, day))
      .flatMap((day) => journal.dayPlans(day))
      .filter((plan) => plan.completed).length,
  }
})

const daily = computed(() =>
  pickQuests(DAILY_QUESTS, DAILY_COUNT, 'daily:' + today).map((quest) =>
    questProgress(quest, metrics.value),
  ),
)
const weekly = computed(() =>
  pickQuests(WEEKLY_QUESTS, WEEKLY_COUNT, 'weekly:' + weekStart).map((quest) =>
    questProgress(quest, metrics.value),
  ),
)
const list = computed(() => (tab.value === 'daily' ? daily.value : weekly.value))
const doneCount = computed(() => list.value.filter((quest) => quest.done).length)
const weekLeft = 7 - ((new Date(today + 'T12:00:00').getDay() + 6) % 7)

function claim(quest) {
  claimed.value = new Set([...claimed.value, quest.id])
}
</script>

<template>
  <div class="quest-layout side-data">
    <div class="subject-tabs" role="tablist" aria-label="퀘스트 종류">
      <button
        id="quest-daily-tab"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === 'daily'"
        @click="tab = 'daily'"
      >
        일일 퀘스트
      </button>
      <button
        id="quest-weekly-tab"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === 'weekly'"
        @click="tab = 'weekly'"
      >
        주간 퀘스트
      </button>
    </div>
    <div class="quest-summary">
      <p v-if="tab === 'daily'">
        오늘의 일일 퀘스트 <strong>{{ DAILY_COUNT }}개</strong>
        <small>· {{ DAILY_QUESTS.length }}개 중 매일 0시에 새로 뽑혀요</small>
      </p>
      <p v-else>
        이번 주 주간 퀘스트 <strong>{{ WEEKLY_COUNT }}개</strong>
        <small
          >· {{ WEEKLY_QUESTS.length }}개 중 월요일 0시에 새로 뽑혀요 ({{ weekLeft }}일 남음)</small
        >
      </p>
      <span class="quest-count">{{ doneCount }}/{{ list.length }} 완료</span>
    </div>
    <ul class="quest-list" :class="{ 'quest-list-weekly': tab === 'weekly' }" role="tabpanel">
      <li
        v-for="quest in list"
        :key="quest.id"
        :class="{ done: quest.done, claimed: claimed.has(quest.id) }"
      >
        <span class="quest-mark" aria-hidden="true"></span>
        <div class="quest-body">
          <strong>{{ quest.title }}</strong>
          <progress :value="quest.current" :max="quest.goal"></progress>
          <small>{{ questValue(quest, quest.current) }}</small>
        </div>
        <span class="quest-reward">내공 +{{ quest.reward }}</span>
        <button
          v-if="quest.done && !claimed.has(quest.id)"
          class="primary quest-claim"
          type="button"
          @click="claim(quest)"
        >
          받기
        </button>
        <span v-else-if="claimed.has(quest.id)" class="quest-state">받음</span>
        <span v-else class="quest-state">진행 중</span>
      </li>
    </ul>
  </div>
</template>
