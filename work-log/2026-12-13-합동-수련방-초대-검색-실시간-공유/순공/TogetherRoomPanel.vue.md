# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

서버에서 수련 상태 변경을 받으면 즉시 조회한다. 타이머는 1초마다 표시하고 15초마다 보정한다. 상단에는 최신 공지와 별도의 고정 글을 배치했다. 수련 전에도 본인과 다른 멤버의 자리 모습을 유지한다.

## 주요 구현

```vue
<script setup>
// 기존 구현 생략
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { getRoomSnapshot, joinRoom, leaveRoom, quitRoom, transferRoomHost } from '@/api/rooms'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomMediaStore } from '@/stores/roomMedia'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
// 수정
import RoomInvitePanel from './RoomInvitePanel.vue'
import RoomActivityPanel from './RoomActivityPanel.vue'
import RoomSeatAvatar from './RoomSeatAvatar.vue'
import RoomSettingsForm from './RoomSettingsForm.vue'

// 기존 구현 생략
const media = useRoomMediaStore()
const yard = useYardStore()

const HOUR = 3_600_000
// 수정
const STATE_ORDER = { studying: 0, away: 1, idle: 2, disconnecting: 3, offline: 4 }
const STATE_LABELS = {
  studying: '수련 중',
  away: '자리 비움',
  idle: '오늘 아직',
// 기존 구현 생략

const room = computed(() => rooms.getRoom(props.itemKey))
const notice = computed(() => {
  if (!room.value) return ''
// 수정
  if (room.value.directoryOnly)
    return room.value.latestNotice ?? room.value.pinnedNotice ?? room.value.description
  return (
    (room.value.notices.find((item) => item.pinned) ?? room.value.notices[0])?.text ??
    room.value.description
  )
// 기존 구현 생략
onScopeDispose(() => controller.abort())

async function loadSnapshot(background = false) {
  const request = ++snapshotRequest
// 수정
  if (!background || loading.value) {
    loading.value = true
    loadError.value = ''
  }
  try {
    const snapshot = await getRoomSnapshot(props.itemKey, controller.signal)
// 수정
    if (!controller.signal.aborted && request === snapshotRequest) {
      loadError.value = ''
      rooms.applySnapshot(snapshot)
      now.value = Date.now()
    }
  } catch (cause) {
    if (!controller.signal.aborted && request === snapshotRequest && (!background || loading.value))
      loadError.value = errorMessage(cause, '수련방 정보를 불러오지 못했어요.')
  } finally {
    if (request === snapshotRequest) loading.value = false
  }
}

// 수정
const now = ref(Date.now())
let tick
let resync
onMounted(() => {
// 수정
  if (!room.value?.directoryOnly) return
  loadSnapshot()
  tick = setInterval(() => {
    now.value = Date.now()
  }, 1000)
  resync = setInterval(() => {
    if (!document.hidden && !loading.value) loadSnapshot(true)
  }, 15000)
})
onScopeDispose(() => {
  clearInterval(tick)
  clearInterval(resync)
})

// 수정
watch([() => media.rosterRevision, () => media.focusRevision], () => {
  if (room.value?.id === media.roomId) loadSnapshot(true)
})

/**
 * 자리 목록
// 수정
 * 1. 서버의 순공에 현재 집중 중인 자리만 경과 시간을 더하고 자정에 초기화
 * 2. 수련 중 → 자리 비움 → 오늘 아직 → 연결 끊김 → 오프라인 순, 같은 상태면 오늘 순공 많은 순
 * 3. 정원까지 남은 자리는 빈 책상으로 채움
 */
const seats = computed(() => {
  if (!room.value) return []
  const members = room.value.directoryOnly
    ? room.value.members
// 수정
        .map((seat) => {
          const midnight = Math.floor((now.value + 9 * HOUR) / (24 * HOUR)) * 24 * HOUR - 9 * HOUR
          const sampled = room.value.sampledAt ?? now.value
          const base = sampled < midnight ? 0 : seat.today
          const elapsed = Math.min(30000, Math.max(0, now.value - Math.max(midnight, sampled)))
          return { ...seat, today: base + (seat.state === 'studying' ? elapsed : 0) }
        })
        .sort((a, b) => STATE_ORDER[a.state] - STATE_ORDER[b.state] || b.today - a.today)
    : room.value.members
        .map((item) =>
          item.me ? { ...item, today: Math.max(item.today, journal.overview().duration) } : item,
        )
// 기존 구현 생략
const studying = computed(() =>
  room.value?.directoryOnly
    ? room.value.studying
    : seats.value.filter((item) => item?.state === 'studying').length,
)
// 수정
const achieved = computed(
  () => seats.value.filter((item) => item && item.today >= room.value.goalHours * HOUR).length,
)
const mine = computed(() => rooms.myProfile(room.value))
const candidates = computed(() => room.value?.members.filter((seat) => !seat.me) ?? [])
const nextHost = ref('')
// 기존 구현 생략
function clock(ms) {
  const total = Math.floor(ms / 1000)
  const pad = (value) => String(value).padStart(2, '0')
// 기존 구현 생략
</script>
<!-- 기존 구현 생략 -->
<template>
  <p v-if="loading" class="hint" role="status">수련방을 불러오는 중이에요.</p>
  <div v-else-if="loadError" class="hint" role="alert">
    {{ loadError }}
    <button type="button" class="quiet-button" @click="loadSnapshot()">다시 시도</button>
    <button
      type="button"
      class="quiet-button"
      @click="yard.openPanel('together', { directory: true })"
    >
      문파로
    </button>
  </div>
  <div v-else-if="room" class="room-view">
    <button
      class="room-notice-bar"
<!-- 기존 구현 생략 -->
      <span class="room-notice-text">{{ notice }}</span>
      <span aria-hidden="true">›</span>
    </button>

    <p
      v-if="room.pinnedNotice && room.pinnedNotice !== notice"
      class="room-notice-text"
      :title="room.pinnedNotice"
    >
      <strong>고정 공지</strong> · {{ room.pinnedNotice }}
    </p>
    <div class="room-status-line">
      <p>
        수련 중 <strong data-room-studying>{{ studying }}명</strong>
        <span class="room-divider" aria-hidden="true"></span>
<!-- 기존 구현 생략 -->
        {{ rooms.memberCount(room) }}/{{ room.capacity }}명 · 방장 {{ room.owner }}
      </p>
    </div>

    <RoomInvitePanel v-if="room.directoryOnly" :room="room" :revision="media.rosterRevision" />
    <ul class="room-seats" aria-label="수련방 자리">
      <li
        v-for="(seat, index) in seats"
        :key="seat?.id ?? seat?.nickname ?? 'empty-' + index"
<!-- 기존 구현 생략 -->
        :data-seat="seat?.me ? 'me' : seat ? 'member' : 'empty'"
      >
        <RoomSeatAvatar
          :display="seat && seat.state !== 'offline' ? seat.display : 'empty'"
          :preview="!room.directoryOnly"
          :look="seat?.look"
          :stream="seat && media.roomId === room.id ? media.streamFor(seat.id, seat.me) : null"
          :state="seat?.state ?? 'offline'"
        />
<!-- 기존 구현 생략 -->
          <span class="room-seat-time">{{ clock(seat.today) }}</span>
          <span class="room-seat-status">{{
            seat.state === 'disconnecting'
              ? STATE_LABELS.disconnecting
              : seat.status
                ? STATE_LABELS[seat.state] + ' · ' + seat.status
                : STATE_LABELS[seat.state]
          }}</span>
          <span v-if="seat.today >= room.goalHours * HOUR" class="room-seat-goal">목표 달성</span>
        </template>
        <span v-else class="room-seat-empty">빈 자리</span>
<!-- 기존 구현 생략 -->
      <button class="quiet-button" type="button" :disabled="exiting" @click="exitRoom(true)">
        그만두기 확인
      </button>
    </div>
    <p v-if="room.directoryOnly" class="hint">
      창을 닫아도 자리는 유지돼요. 문파로 나가면 접속만 종료되고, 방을 그만두면 멤버에서 빠져요.
    </p>
    <footer class="room-footer">
      <p v-if="mine">
        내 자리 <strong>{{ mine.nickname }}</strong>
        <span>{{
<!-- 기존 구현 생략 -->
</template>
```
