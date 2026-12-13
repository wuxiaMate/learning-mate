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
