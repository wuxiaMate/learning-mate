<script setup>
// 화산파 또는 합동 수련방 멤버끼리의 누적·주간 순위, 상위 단상과 내 주변 순위 표시 패널
import { computed, onUnmounted, ref } from 'vue'
import { getRoomRanking } from '@/api/rooms'
import { getHwasanRanking } from '@/api/statistics'
import { useApiQuery } from '@/composables/useApiQuery'
import {
  formatDuration,
  SERVICE_TIME_ZONE,
  shiftDate,
  startOfWeek,
  zonedDateKey,
} from '@/lib/dates'
import { REALMS, TIERS, realmImage } from '@/lib/growth'
import { PANEL_PROPS } from '@/lib/panel'

const props = defineProps(PANEL_PROPS)
// 패널은 열 때마다 새로 만들어지므로 방 순위 여부는 처음 한 번만 판단
const roomId = props.name === 'together-ranking' ? props.itemKey : null
const nameLabel = roomId ? '닉네임' : '무호'
const TABS = { total: '누적 내공', week: '이번 주 내공' }
const PODIUM_ORDER = [2, 1, 3]
const EMPTY_MESSAGES = {
  NO_SNAPSHOT: '첫 집계가 끝나면 순위를 볼 수 있어요.',
  NO_INNER_POWER: '첫 수련을 마치면 순위에 올라요',
  NO_WEEK_SCORE: '이번 주에 내공을 얻으면 순위에 올라요',
  AWAITING_NEXT_SNAPSHOT: '다음 집계에서 순위를 확인할 수 있어요.',
}
const realmNames = Object.fromEntries(REALMS.map(({ code, name }) => [code, name]))
const tierNames = Object.fromEntries(TIERS.map(({ code, name }) => [code, name]))
const tab = ref('total')
const period = computed(() => tab.value.toUpperCase())
const weekStart = ref('')
let rolloverTimer
/**
 * 1. 현재 시각을 한국 날짜로 변환해 이번 주 월요일 계산
 * 2. 다음 월요일 0시에 같은 계산을 다시 실행하도록 예약
 */
function trackWeek() {
  const now = Date.now()
  weekStart.value = startOfWeek(zonedDateKey(now, SERVICE_TIME_ZONE))
  const nextWeek = shiftDate(weekStart.value, 7)
  rolloverTimer = window.setTimeout(trackWeek, Date.parse(nextWeek + 'T00:00:00+09:00') - now)
}
trackWeek()
/** 1. 주간 탭의 조회 키에 주 시작일을 포함해 월요일 경계에서 재조회 */
const query = computed(() => ({
  period: period.value,
  weekStart: period.value === 'WEEK' ? weekStart.value : null,
}))
const { data, loading, error, refresh } = useApiQuery(
  query,
  ({ period }, signal) =>
    roomId ? getRoomRanking(roomId, period, signal) : getHwasanRanking(period, signal),
  roomId ? '방 순위를 불러오지 못했어요.' : '화산파 랭킹을 불러오지 못했어요.',
)
const refreshTimer = window.setInterval(refresh, 60_000)
onUnmounted(() => {
  window.clearInterval(refreshTimer)
  window.clearTimeout(rolloverTimer)
})

/**
 * 1. 응답의 탭이 현재 탭과 다르면 표시 보류
 * 2. 주간 응답의 주 시작일이 바뀐 경우 지난주 순위 제외
 */
const board = computed(() => {
  if (data.value?.period !== period.value) return null
  if (period.value === 'WEEK' && data.value.periodStart !== weekStart.value) return null
  return data.value
})
/** 1. 공동 순위 숫자와 별개인 표시 위치 기준으로 단상에 2·1·3번째 행 배치 */
const podium = computed(() =>
  PODIUM_ORDER.map((position) => board.value?.top.find((row) => row.position === position)).filter(
    Boolean,
  ),
)
/**
 * 1. 상위 목록과 내 주변 목록을 하나의 표시 순서로 구성
 * 2. 위치가 이어지지 않는 행에 생략 표시를 지정하고 단상에 있는 행 제외
 */
const rest = computed(() => {
  if (!board.value) return []
  const rows = [...board.value.top, ...board.value.nearMe]
  return rows
    .map((row, index) => ({
      ...row,
      gap: index > 0 && row.position !== rows[index - 1].position + 1,
    }))
    .filter((row) => row.position > 3)
})
const mine = computed(() => board.value?.me)
const formatter = new Intl.DateTimeFormat('ko-KR', {
  timeZone: SERVICE_TIME_ZONE,
  month: 'numeric',
  day: 'numeric',
  weekday: 'short',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
/** 1. 실제 집계 시각이 있는 경우 한국 시각으로 변환하고 표시 문자열 구성 */
const updatedAt = computed(() => {
  if (!board.value?.capturedAt) return ''
  const parts = Object.fromEntries(
    formatter
      .formatToParts(new Date(board.value.capturedAt))
      .map(({ type, value }) => [type, value]),
  )
  return `${parts.month}.${parts.day} (${parts.weekday}) ${parts.hour}:${parts.minute}`
})
const maxScore = computed(() => board.value?.top[0]?.score ?? rest.value[0]?.score ?? 1)
const showsCurrentWeekFocus = computed(() => {
  const capturedAt = board.value?.capturedAt
  return (
    capturedAt &&
    startOfWeek(zonedDateKey(Date.parse(capturedAt), SERVICE_TIME_ZONE)) === weekStart.value
  )
})

/** 1. 이번 주에 집계한 순공만 표시하고 지난주 집계 또는 빈 값은 대시로 표시 */
function weekFocus(row) {
  return showsCurrentWeekFocus.value && row.weekFocusSeconds != null
    ? formatDuration(row.weekFocusSeconds * 1000)
    : '–'
}

/**
 * 1. 첫 진입(NEW)은 비교할 이전 순위가 없으므로 순위 유지와 같게 표시
 * 2. 상승·하락은 이동 폭과 접근성 레이블을 함께 구성
 */
function change(row) {
  if (row.changeType !== 'UP' && row.changeType !== 'DOWN') {
    return { mark: '–', label: '변동 없음', kind: 'same' }
  }
  const up = row.changeType === 'UP'
  return {
    mark: (up ? '▲' : '▼') + Math.abs(row.rankDelta),
    label: `${Math.abs(row.rankDelta)}계단 ${up ? '오름' : '내림'}`,
    kind: up ? 'up' : 'down',
  }
}
</script>

<template>
  <div class="ranking-layout side-data">
    <div class="feature-tabs" role="tablist" aria-label="랭킹 종류">
      <button
        v-for="(label, key) in TABS"
        :id="`ranking-${key}-tab`"
        :key="key"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === key"
        @click="tab = key"
      >
        {{ label }}
      </button>
      <p v-if="updatedAt" class="ranking-updated">{{ updatedAt }} 기준</p>
    </div>

    <p v-if="error" class="journal-empty" role="alert">
      {{ error }}
      <button class="side-text-button" type="button" @click="refresh">다시 불러오기</button>
    </p>
    <p v-else-if="loading && !board" class="journal-empty" role="status">
      랭킹을 불러오는 중이에요.
    </p>
    <p v-else-if="!board && period === 'WEEK'" class="journal-empty" role="status">
      이번 주 집계가 끝나면 순위를 볼 수 있어요.
    </p>
    <section v-if="mine" class="ranking-mine" aria-label="내 순위">
      <p>
        <strong data-ranking-mine>{{ mine.rank }}위</strong>
        <span v-if="roomId">{{ board.memberCount }}명 중</span>
        <span v-else>상위 {{ mine.topPercent }}%</span>
      </p>
      <dl>
        <div>
          <dt>{{ TABS[tab] }}</dt>
          <dd>{{ mine.score.toLocaleString() }}</dd>
        </div>
        <div>
          <dt>경지</dt>
          <dd>{{ realmNames[mine.realmCode] }} {{ tierNames[mine.realmTier] }}</dd>
        </div>
        <div>
          <dt>지난 집계보다</dt>
          <dd :class="`rank-${change(mine).kind}`">{{ change(mine).mark }}</dd>
        </div>
      </dl>
    </section>

    <p v-else-if="board?.emptyReason" class="journal-empty" role="status">
      {{ EMPTY_MESSAGES[board.emptyReason] }}
    </p>
    <ol v-if="podium.length" class="ranking-podium" aria-label="상위 3인">
      <li
        v-for="row in podium"
        :key="row.position"
        :class="[`podium-${row.position}`, { 'ranking-me': row.isMe }]"
      >
        <span class="podium-figure"
          ><img :src="realmImage({ code: row.appearanceCode ?? row.realmCode })" alt=""
        /></span>
        <span class="podium-rank">{{ row.rank }}</span>
        <strong class="podium-name"
          ><span>{{ row.nickname }}</span
          ><small v-if="row.isMe">(나)</small></strong
        >
        <small>{{ realmNames[row.realmCode] }} {{ tierNames[row.realmTier] }}</small>
        <span class="podium-score">{{ row.score.toLocaleString() }}</span>
        <small class="podium-focus"
          >이번 주 순공 <span>{{ weekFocus(row) }}</span></small
        >
      </li>
    </ol>

    <!-- 고정 열 폭으로 모든 행의 칸 경계와 구분선을 한 줄에 맞춘다. -->
    <table v-if="rest.length" class="ranking-table">
      <colgroup>
        <col class="ranking-col-rank" />
        <col />
        <col class="ranking-col-realm" />
        <col class="ranking-col-score" />
        <col class="ranking-col-week" />
      </colgroup>
      <thead>
        <tr>
          <th scope="col">순위</th>
          <th scope="col">{{ nameLabel }}</th>
          <th scope="col">경지</th>
          <th scope="col" class="ranking-num">{{ TABS[tab] }}</th>
          <th scope="col" class="ranking-num">이번 주 순공</th>
        </tr>
      </thead>
      <tbody>
        <template v-for="row in rest" :key="row.position">
          <tr v-if="row.gap" class="ranking-gap" aria-hidden="true">
            <td colspan="5">⋮</td>
          </tr>
          <tr :class="{ 'ranking-me': row.isMe }" :data-ranking-row="row.rank">
            <td>
              <span class="ranking-rank">{{ row.rank }}</span>
              <small
                v-if="change(row).kind !== 'same'"
                :class="`rank-${change(row).kind}`"
                :aria-label="change(row).label"
                >{{ change(row).mark }}</small
              >
            </td>
            <th scope="row">
              <span class="ranking-name">{{ row.nickname }}</span
              ><small v-if="row.isMe"> (나)</small>
            </th>
            <td>{{ realmNames[row.realmCode] }} {{ tierNames[row.realmTier] }}</td>
            <td class="ranking-num">
              <b>{{ row.score.toLocaleString() }}</b>
              <span class="ranking-bar" aria-hidden="true"
                ><span :style="{ width: (row.score / maxScore) * 100 + '%' }"></span
              ></span>
            </td>
            <td class="ranking-num">{{ weekFocus(row) }}</td>
          </tr>
        </template>
      </tbody>
    </table>
    <p class="hint ranking-hint">
      <template v-if="roomId">방 멤버끼리 화산파 랭킹 집계를 다시 비교해요. </template>내공은 폐관
      수련·운기 조식·퀘스트 보상으로 쌓여요. 이번 주 순위는 월요일 0시에 새로 집계해요.
    </p>
  </div>
</template>
