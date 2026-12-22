<script setup>
// 합동 수련방: 공지 바, 수련 중 인원, 정원만큼의 자리(백여우·여우 실루엣·방석)와 오늘 순공
// 수련 중에도 일시정지 없이 열어 볼 수 있어요.
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { getRoomSnapshot, joinRoom, leaveRoom, quitRoom, transferRoomHost } from '@/api/rooms'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomConnectionsStore } from '@/stores/roomConnections'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RoomInvitePanel from './RoomInvitePanel.vue'
import RoomActivityPanel from './RoomActivityPanel.vue'
import RoomSeatAvatar from './RoomSeatAvatar.vue'
import RoomSettingsForm from './RoomSettingsForm.vue'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const connections = useRoomConnectionsStore()
const training = useTrainingStore()
const yard = useYardStore()

const HOUR = 3_600_000
const STATE_ORDER = { studying: 0, away: 1, idle: 2, disconnecting: 3, online: 4, offline: 5 }
const STATE_LABELS = {
  studying: '수련 중',
  away: '자리 비움',
  idle: '오늘 아직',
  disconnecting: '연결 끊김',
  online: '접속 중 · 방 밖',
  offline: '오프라인',
}

const room = computed(() => rooms.getRoom(props.itemKey))
const connection = computed(() => connections.statusOf(props.itemKey))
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
  rooms.currentRoom = room.value.id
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

watch([() => connection.value.rosterRevision, () => connection.value.focusRevision], () => {
  if (room.value?.directoryOnly) loadSnapshot(true)
})

/**
 * 자리 목록
 * 1. 서버의 순공에 현재 집중 중인 자리만 경과 시간을 더하고 자정에 초기화
 * 2. 수련 중 → 자리 비움 → 대기(접속 중·오늘 아직) → 연결 끊김 → 앱만 접속 → 오프라인 순, 같은 상태면 오늘 순공 많은 순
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

/**
 * 수련 버튼
 * 1. 수련 화면 위에서 방을 연 경우 창을 닫고 수련 화면으로 복귀 (타이머는 계속 진행)
 * 2. 멈춰 둔 수련이 있으면 이어하기, 없으면 폐관 수련·운기 조식 선택으로 이동
 */
const trainingAction = computed(() => {
  if (!training.session) return { label: '수련 시작', panel: 'training' }
  return training.sceneActive
    ? { label: '수련 화면으로' }
    : { label: '수련 이어하기', panel: 'prepare' }
})

function openTraining() {
  const { panel } = trainingAction.value
  if (panel) yard.openPanel(panel)
  else yard.closePanel()
}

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

/**
 * 자리 상태 문구
 * 1. 대기 중이면 오늘 순공이 있을 때 '접속 중', 없을 때 '오늘 아직'
 * 2. 연결이 끊겼거나 방 밖이면 상태만 표시, 그 외에는 상태 메시지를 함께 표시
 */
function seatLabel(seat) {
  const label = seat.state === 'idle' && seat.today > 0 ? '접속 중' : STATE_LABELS[seat.state]
  const hidesMessage = ['disconnecting', 'online'].includes(seat.state)
  return seat.status && !hidesMessage ? `${label} · ${seat.status}` : label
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
    <button type="button" class="quiet-button" @click="yard.openPanel('together')">방 목록</button>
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
        <button
          v-if="room.directoryOnly"
          class="quiet-button room-ranking-button"
          type="button"
          data-open="together-ranking"
          @click="yard.openPanel('together-ranking', { key: room.id })"
        >
          방 순위
        </button>
      </p>
    </div>

    <RoomInvitePanel v-if="room.directoryOnly" :room="room" :revision="connection.rosterRevision" />
    <ul class="room-seats" aria-label="수련방 자리">
      <li
        v-for="(seat, index) in seats"
        :key="seat?.id ?? seat?.nickname ?? 'empty-' + index"
        class="room-seat"
        :class="[seat ? `state-${seat.state}` : 'state-empty', { 'is-me': seat?.me }]"
        :data-seat="seat?.me ? 'me' : seat ? 'member' : 'empty'"
      >
        <RoomSeatAvatar :state="seat?.state ?? 'empty'" />
        <template v-if="seat">
          <strong class="room-seat-name"
            >{{ seat.nickname }}<small v-if="seat.me"> (나)</small
            ><small v-else-if="seat.owner"> 방장</small></strong
          >
          <span class="room-seat-time">{{ clock(seat.today) }}</span>
          <span class="room-seat-status">{{ seatLabel(seat) }}</span>
          <span v-if="seat.today >= room.goalHours * HOUR" class="room-seat-goal">목표 달성</span>
        </template>
        <span v-else class="room-seat-empty">빈 자리</span>
      </li>
    </ul>

    <RoomActivityPanel
      v-if="room.directoryOnly"
      :room-id="room.id"
      :revision="connection.rosterRevision"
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
    <p v-if="connection.state === 'reconnecting'" class="hint" role="status">
      연결이 끊겼어요. 수련방에 다시 연결하는 중이에요.
    </p>
    <div v-if="['expired', 'replaced'].includes(connection.state)" class="schedule-actions">
      <p class="hint" role="status">
        {{
          connection.state === 'replaced'
            ? '다른 탭에서 수련방에 연결했어요.'
            : '연결이 종료됐어요. 멤버 자리는 남아 있어요.'
        }}
      </p>
      <button type="button" class="quiet-button" :disabled="rejoining" @click="rejoin">
        다시 입장
      </button>
    </div>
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
      창을 닫거나 다른 방에 들어가도 이 방에 남아 있어요. 방에서 나가면 접속만 끝나고, 방을 그만두면
      멤버에서 빠져요.
    </p>
    <footer class="room-footer">
      <p v-if="mine">
        내 자리 <strong>{{ mine.nickname }}</strong>
      </p>
      <button
        class="side-text-button"
        type="button"
        data-open="together"
        @click="yard.openPanel('together')"
      >
        ‹ 방 목록
      </button>
      <button class="quiet-button" type="button" :disabled="exiting" @click="exitRoom()">
        방에서 나가기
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
      <button class="primary" type="button" :data-open="trainingAction.panel" @click="openTraining">
        {{ trainingAction.label }}
      </button>
    </footer>
  </div>
</template>
