<script setup>
// 합동 수련방: 공지 바, 수련 중 인원, 정원만큼의 자리(카메라·영물·빈 책상)와 오늘 순공
import { computed } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
import RoomSeatAvatar from './RoomSeatAvatar.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const HOUR = 3_600_000
const STATE_ORDER = { studying: 0, away: 1, offline: 2 }
const STATE_LABELS = { studying: '수련 중', away: '자리 비움', offline: '오늘 아직' }

const room = computed(() => rooms.getRoom(props.itemKey))
const notice = computed(
  () => room.value?.notices.find((item) => item.pinned) ?? room.value?.notices[0],
)
const myToday = journal.overview().duration

/**
 * 자리 목록
 * 1. 내 자리 오늘 순공은 수련록의 오늘 순공으로 표시
 * 2. 수련 중 → 자리 비움 → 오프라인 순, 같은 상태면 오늘 순공 많은 순
 * 3. 정원까지 남은 자리는 빈 책상으로 채움
 */
const seats = computed(() => {
  if (!room.value) return []
  const members = room.value.members
    .map((item) => (item.me ? { ...item, today: Math.max(item.today, myToday) } : item))
    .toSorted((a, b) => STATE_ORDER[a.state] - STATE_ORDER[b.state] || b.today - a.today)
  const empty = Array.from(
    { length: Math.max(0, room.value.capacity - members.length) },
    () => null,
  )
  return [...members, ...empty]
})
const studying = computed(() => seats.value.filter((item) => item?.state === 'studying').length)
const achieved = computed(
  () => seats.value.filter((item) => item && item.today >= room.value.goalHours * HOUR).length,
)
const mine = computed(() => rooms.myProfile(room.value))

function clock(ms) {
  const total = Math.floor(ms / 1000)
  const pad = (value) => String(value).padStart(2, '0')
  return `${Math.floor(total / 3600)}:${pad(Math.floor(total / 60) % 60)}:${pad(total % 60)}`
}
</script>

<template>
  <div v-if="room" class="room-view">
    <button
      class="room-notice-bar"
      type="button"
      data-open="together-notice"
      @click="yard.openPanel('together-notice', { key: room.id })"
    >
      <span class="room-notice-icon" aria-hidden="true">告</span>
      <span class="room-notice-label">방 소개·공지</span>
      <span class="room-notice-text">{{ notice?.text ?? room.description }}</span>
      <span aria-hidden="true">›</span>
    </button>

    <div class="room-status-line">
      <p>
        수련 중 <strong data-room-studying>{{ studying }}명</strong>
        <span class="room-divider" aria-hidden="true"></span>
        하루 목표 {{ room.goalHours }}시간 달성 <strong>{{ achieved }}명</strong>
      </p>
      <p class="room-status-meta">
        <span class="room-tag">{{ room.category }}</span>
        {{ rooms.memberCount(room) }}/{{ room.capacity }}명 · 방장 {{ room.owner }}
      </p>
    </div>

    <ul class="room-seats" aria-label="수련방 자리">
      <li
        v-for="(seat, index) in seats"
        :key="seat?.nickname ?? 'empty-' + index"
        class="room-seat"
        :class="[seat ? `state-${seat.state}` : 'state-empty', { 'is-me': seat?.me }]"
        :data-seat="seat?.me ? 'me' : seat ? 'member' : 'empty'"
      >
        <RoomSeatAvatar
          :display="seat && seat.state !== 'offline' ? seat.display : 'empty'"
          :look="seat?.look"
          :state="seat?.state ?? 'offline'"
        />
        <template v-if="seat">
          <strong class="room-seat-name"
            >{{ seat.nickname }}<small v-if="seat.me"> (나)</small
            ><small v-else-if="seat.owner"> 방장</small></strong
          >
          <span class="room-seat-time">{{ clock(seat.today) }}</span>
          <span class="room-seat-status">{{ seat.status || STATE_LABELS[seat.state] }}</span>
          <span v-if="seat.today >= room.goalHours * HOUR" class="room-seat-goal">목표 달성</span>
        </template>
        <span v-else class="room-seat-empty">빈 자리</span>
      </li>
    </ul>

    <footer class="room-footer">
      <p v-if="mine">
        내 자리 <strong>{{ mine.nickname }}</strong>
        <span>{{ mine.display === 'camera' ? '카메라 공유 중' : '영물로 앉음' }}</span>
      </p>
      <button
        class="side-text-button"
        type="button"
        data-open="together"
        @click="yard.openPanel('together')"
      >
        ‹ 문파로 나가기
      </button>
      <button
        class="quiet-button"
        type="button"
        data-open="together-join"
        @click="yard.openPanel('together-join', { key: room.id })"
      >
        내 자리 설정
      </button>
      <button class="primary" type="button" data-open="prepare" @click="yard.openPanel('prepare')">
        폐관 수련 시작
      </button>
    </footer>
  </div>
</template>
