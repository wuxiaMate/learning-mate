<script setup>
// 합동 수련방: 공지 바, 수련 중 인원, 정원만큼의 자리(카메라·영물·빈 책상)와 오늘 순공
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { getRoomSnapshot, joinRoom, leaveRoom, quitRoom, transferRoomHost } from '@/api/rooms'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomMediaStore } from '@/stores/roomMedia'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
import RoomInvitePanel from './RoomInvitePanel.vue'
import RoomActivityPanel from './RoomActivityPanel.vue'
import RoomSeatAvatar from './RoomSeatAvatar.vue'
import RoomSettingsForm from './RoomSettingsForm.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const media = useRoomMediaStore()
const yard = useYardStore()

const HOUR = 3_600_000
const STATE_ORDER = { studying: 0, away: 1, idle: 2, disconnecting: 3, offline: 4 }
const STATE_LABELS = {
  studying: '수련 중',
  away: '자리 비움',
  idle: '오늘 아직',
  disconnecting: '연결 끊김',
  offline: '오프라인',
}

const room = computed(() => rooms.getRoom(props.itemKey))
const notice = computed(() => {
  if (!room.value) return ''
  if (room.value.directoryOnly)
    return room.value.latestNotice ?? room.value.pinnedNotice ?? room.value.description
  return (
    (room.value.notices.find((item) => item.pinned) ?? room.value.notices[0])?.text ??
    room.value.description
  )
})
const loading = ref(Boolean(room.value?.directoryOnly))
const loadError = ref('')
let snapshotRequest = 0
const controller = new AbortController()
onScopeDispose(() => controller.abort())

async function loadSnapshot(background = false) {
  const request = ++snapshotRequest
  if (!background || loading.value) {
    loading.value = true
    loadError.value = ''
  }
  try {
    const snapshot = await getRoomSnapshot(props.itemKey, controller.signal)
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

const now = ref(Date.now())
let tick
let resync
onMounted(() => {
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

watch([() => media.rosterRevision, () => media.focusRevision], () => {
  if (room.value?.id === media.roomId) loadSnapshot(true)
})

/**
 * 자리 목록
 * 1. 서버의 순공에 현재 집중 중인 자리만 경과 시간을 더하고 자정에 초기화
 * 2. 수련 중 → 자리 비움 → 오늘 아직 → 연결 끊김 → 오프라인 순, 같은 상태면 오늘 순공 많은 순
 * 3. 정원까지 남은 자리는 빈 책상으로 채움
 */
const seats = computed(() => {
  if (!room.value) return []
  const members = room.value.directoryOnly
    ? room.value.members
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
        .toSorted((a, b) => STATE_ORDER[a.state] - STATE_ORDER[b.state] || b.today - a.today)
  const empty = Array.from(
    { length: Math.max(0, room.value.capacity - members.length) },
    () => null,
  )
  return [...members, ...empty]
})
const studying = computed(() =>
  room.value?.directoryOnly
    ? room.value.studying
    : seats.value.filter((item) => item?.state === 'studying').length,
)
const achieved = computed(
  () => seats.value.filter((item) => item && item.today >= room.value.goalHours * HOUR).length,
)
const mine = computed(() => rooms.myProfile(room.value))
const candidates = computed(() => room.value?.members.filter((seat) => !seat.me) ?? [])
const nextHost = ref('')
const transferring = ref(false)
const transferError = ref('')
const confirmingQuit = ref(false)
const exiting = ref(false)
const exitError = ref('')
const rejoining = ref(false)

async function transferHost() {
  if (!nextHost.value || transferring.value) return
  transferring.value = true
  transferError.value = ''
  try {
    await transferRoomHost(room.value.id, nextHost.value, room.value.version, controller.signal)
    if (controller.signal.aborted) return
    nextHost.value = ''
    await loadSnapshot()
  } catch (cause) {
    if (controller.signal.aborted) return
    transferError.value = errorMessage(cause, '방장을 넘기지 못했어요.')
    if (errorCode(cause) === 'CONCURRENT_MODIFICATION') await loadSnapshot()
  } finally {
    transferring.value = false
  }
}

async function exitRoom(quit = false) {
  if (exiting.value) return
  const current = room.value
  if (!current) return
  exiting.value = true
  exitError.value = ''
  try {
    if (current.directoryOnly) {
      if (quit) await quitRoom(current.id, mine.value?.id, controller.signal)
      else await leaveRoom(current.id, current.participationId, controller.signal)
      if (controller.signal.aborted) return
    }
    rooms.finishExit(current.id, quit)
    yard.openPanel('together')
  } catch (cause) {
    if (!controller.signal.aborted)
      exitError.value = errorMessage(cause, '수련방에서 나가지 못했어요.')
  } finally {
    exiting.value = false
  }
}

async function rejoin() {
  if (rejoining.value || !room.value) return
  rejoining.value = true
  exitError.value = ''
  try {
    const result = await joinRoom(room.value.id, {}, controller.signal)
    if (controller.signal.aborted) return
    rooms.acceptParticipation(result)
    await loadSnapshot()
  } catch (cause) {
    if (!controller.signal.aborted) exitError.value = errorMessage(cause, '다시 입장하지 못했어요.')
  } finally {
    rejoining.value = false
  }
}

function clock(ms) {
  const total = Math.floor(ms / 1000)
  const pad = (value) => String(value).padStart(2, '0')
  return `${Math.floor(total / 3600)}:${pad(Math.floor(total / 60) % 60)}:${pad(total % 60)}`
}
</script>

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
      type="button"
      data-open="together-notice"
      @click="yard.openPanel('together-notice', { key: room.id })"
    >
      <span class="room-notice-icon" aria-hidden="true">告</span>
      <span class="room-notice-label">방 소개·공지</span>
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
        하루 목표 {{ room.goalHours }}시간 달성 <strong>{{ achieved }}명</strong>
      </p>
      <p class="room-status-meta">
        <span class="room-tag">{{ room.category }}</span>
        {{ rooms.memberCount(room) }}/{{ room.capacity }}명 · 방장 {{ room.owner }}
      </p>
    </div>

    <RoomInvitePanel v-if="room.directoryOnly" :room="room" :revision="media.rosterRevision" />
    <ul class="room-seats" aria-label="수련방 자리">
      <li
        v-for="(seat, index) in seats"
        :key="seat?.id ?? seat?.nickname ?? 'empty-' + index"
        class="room-seat"
        :class="[seat ? `state-${seat.state}` : 'state-empty', { 'is-me': seat?.me }]"
        :data-seat="seat?.me ? 'me' : seat ? 'member' : 'empty'"
      >
        <RoomSeatAvatar
          :display="seat && seat.state !== 'offline' ? seat.display : 'empty'"
          :preview="!room.directoryOnly"
          :look="seat?.look"
          :stream="seat && media.roomId === room.id ? media.streamFor(seat.id, seat.me) : null"
          :state="seat?.state ?? 'offline'"
        />
        <template v-if="seat">
          <strong class="room-seat-name"
            >{{ seat.nickname }}<small v-if="seat.me"> (나)</small
            ><small v-else-if="seat.owner"> 방장</small></strong
          >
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
      </li>
    </ul>

    <RoomActivityPanel
      v-if="room.directoryOnly"
      :room-id="room.id"
      :revision="media.rosterRevision"
    />
    <RoomSettingsForm
      v-if="room.directoryOnly && room.owned"
      :room="room"
      @updated="loadSnapshot(true)"
    />

    <form
      v-if="room.directoryOnly && room.owned && candidates.length"
      class="side-form-line"
      @submit.prevent="transferHost"
    >
      <label class="schedule-field">
        새 방장
        <select v-model="nextHost">
          <option value="">멤버 선택</option>
          <option v-for="seat in candidates" :key="seat.id" :value="seat.id">
            {{ seat.nickname }}
          </option>
        </select>
      </label>
      <button class="quiet-button" type="submit" :disabled="!nextHost || transferring">
        방장 넘기기
      </button>
      <p v-if="transferError" class="hint" role="alert">{{ transferError }}</p>
    </form>
    <p
      v-if="media.roomId === room.id && media.connectionState === 'reconnecting'"
      class="hint"
      role="status"
    >
      연결이 끊겼어요. 수련방에 다시 연결하는 중이에요.
    </p>
    <div
      v-if="media.roomId === room.id && ['expired', 'replaced'].includes(media.connectionState)"
      class="schedule-actions"
    >
      <p class="hint" role="status">
        {{
          media.connectionState === 'replaced'
            ? '다른 탭에서 수련방에 연결했어요.'
            : '연결이 종료됐어요. 멤버 자리는 남아 있어요.'
        }}
      </p>
      <button type="button" class="quiet-button" :disabled="rejoining" @click="rejoin">
        다시 입장
      </button>
    </div>
    <p v-if="media.roomId === room.id && media.error" class="hint" role="status">
      {{ media.error }}
    </p>
    <!-- 본인 카메라의 분석 상태를 수련방 안내에 표시한다. -->
    <p
      v-if="media.roomId === room.id && media.analysis && media.analysis.presence !== 'PRESENT'"
      class="hint"
      role="status"
    >
      {{ media.analysis.presence === 'UNKNOWN' ? '카메라 분석이 잠시 중단됐어요.' : '카메라에서 상체가 보이지 않아요.' }}
    </p>
    <p v-if="media.roomId === room.id && media.analysis?.usingPhone" class="hint" role="status">
      휴대폰을 사용하는 동작이 감지됐어요.
    </p>
    <p v-if="exitError" class="hint" role="alert">{{ exitError }}</p>
    <div v-if="confirmingQuit" class="schedule-actions">
      <p class="hint">방을 그만두면 멤버 자리가 비고, 다시 들어오려면 입장 준비부터 해야 해요.</p>
      <button
        class="quiet-button"
        type="button"
        :disabled="exiting"
        @click="confirmingQuit = false"
      >
        취소
      </button>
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
          media.roomId === room.id && media.localStream ? '카메라 공유 중' : '영물로 앉음'
        }}</span>
      </p>
      <button
        class="side-text-button"
        type="button"
        data-open="together"
        :disabled="exiting"
        @click="exitRoom()"
      >
        ‹ 문파로 나가기
      </button>
      <button
        v-if="media.roomId === room.id && media.localStream"
        class="quiet-button"
        type="button"
        @click="rooms.stopSharing"
      >
        영상 끄기
      </button>
      <button
        v-if="room.directoryOnly"
        class="quiet-button"
        type="button"
        :disabled="exiting || confirmingQuit"
        @click="confirmingQuit = true"
      >
        방 그만두기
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
