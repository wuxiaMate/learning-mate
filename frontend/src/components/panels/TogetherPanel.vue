<script setup>
// 문파: '방 찾기'(공개 방 전체)와 '참여한 방'(내가 멤버인 방) 탭, 방마다 하루 목표·인원·수련 중 인원·잠금 여부 표시
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue'
import { ROOM_CATEGORY_LABELS, joinRoom, listRooms, resolveInvite } from '@/api/rooms'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()
const TABS = { find: '방 찾기', joined: '참여한 방' }
const joinedOnly = computed(() => rooms.directoryTab === 'joined')
const activeRoomIds = ref([])
const category = ref('')
const list = ref([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
const retry = ref(0)
const joining = ref(false)
const entryError = ref('')
const entryController = new AbortController()
onScopeDispose(() => entryController.abort())

const search = ref('')
const query = ref('')
const invite = ref(sessionStorage.getItem('room-invite') || '')
watch(search, (value, _, cleanup) => {
  const timer = setTimeout(() => (query.value = value.trim()), 250)
  cleanup(() => clearTimeout(timer))
})

onMounted(() => {
  if (invite.value) {
    sessionStorage.removeItem('room-invite')
    openInvite()
  }
})

async function openInvite() {
  if (joining.value) return
  joining.value = true
  entryError.value = ''
  try {
    let code = invite.value.trim()
    if (/^https?:/i.test(code)) code = new URL(code).searchParams.get('invite') || ''
    const room = await resolveInvite(code, entryController.signal)
    if (entryController.signal.aborted) return
    if (isFull(room)) {
      entryError.value = '이미 정원이 찬 방이에요.'
      return
    }
    joining.value = false
    await enterRoom(room)
  } catch (cause) {
    if (!entryController.signal.aborted)
      entryError.value =
        cause.response?.status === 404 || cause instanceof TypeError
          ? '유효하지 않거나 만료된 초대예요. 코드를 다시 확인해 주세요.'
          : errorMessage(cause, '초대를 확인하지 못했어요.')
  } finally {
    joining.value = false
  }
}

watch(
  [() => rooms.directoryTab, category, retry, query],
  async (_, __, onCleanup) => {
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    loading.value = true
    error.value = ''
    list.value = []
    total.value = 0
    try {
      const directory = await listRooms(
        { category: category.value, query: query.value, joined: joinedOnly.value },
        controller.signal,
      )
      if (controller.signal.aborted) return
      list.value = directory.rooms
      total.value = directory.totalCount
      activeRoomIds.value = directory.activeRoomIds
    } catch (cause) {
      if (!controller.signal.aborted)
        error.value = errorMessage(cause, '방 목록을 불러오지 못했어요.')
    } finally {
      if (!controller.signal.aborted) loading.value = false
    }
  },
  { immediate: true },
)

/**
 * 방 입장 버튼
 * 1. 이미 멤버인 방이면 바로 수련방으로 이동
 * 2. 아니면 입장 준비(비밀번호·닉네임)로 이동
 */
async function enterRoom(room) {
  if (joining.value) return
  entryError.value = ''
  const entryRoom = rooms.rememberDirectoryRoom(room)
  if (entryRoom.directoryOnly && room.member) {
    joining.value = true
    try {
      const result = await joinRoom(room.id, {}, entryController.signal)
      if (entryController.signal.aborted) return
      rooms.acceptParticipation(result)
      yard.openPanel('together-room', { key: room.id })
    } catch (cause) {
      if (!entryController.signal.aborted)
        entryError.value = errorMessage(cause, '수련방에 들어가지 못했어요.')
    } finally {
      joining.value = false
    }
    return
  }
  if (entryRoom.directoryOnly) {
    yard.openPanel('together-join', { key: room.id })
    return
  }
  const seat = rooms.myProfile(entryRoom)
  if (seat) {
    rooms.enter(entryRoom, seat)
    yard.openPanel('together-room', { key: room.id })
  } else yard.openPanel('together-join', { key: room.id })
}

function isFull(room) {
  return room.memberCount >= room.capacity && !room.member
}

function isInside(room) {
  return activeRoomIds.value.includes(room.id)
}

const emptyMessage = computed(() => {
  if (query.value) return '검색 결과가 없어요. 검색어나 카테고리를 바꿔 보세요.'
  if (joinedOnly.value)
    return category.value
      ? '이 카테고리에는 참여한 방이 없어요.'
      : '아직 참여한 방이 없어요. 방 찾기에서 함께할 방을 골라 보세요.'
  return '이 카테고리에는 아직 방이 없어요. 첫 방을 만들어 보세요.'
})
</script>

<template>
  <section class="room-list-view">
    <header class="side-section-heading">
      <h3>
        합동 수련방 <small>{{ total }}곳</small>
      </h3>
      <button
        class="primary room-create-button"
        type="button"
        data-open="together-create"
        @click="yard.openPanel('together-create')"
      >
        + 방 만들기
      </button>
    </header>
    <div class="room-tabs" role="group" aria-label="방 목록 종류">
      <button
        v-for="(label, id) in TABS"
        :key="id"
        type="button"
        :aria-pressed="rooms.directoryTab === id"
        :data-room-tab="id"
        @click="rooms.directoryTab = id"
      >
        {{ label }}
      </button>
    </div>
    <div class="room-tools">
      <input
        v-model="search"
        type="search"
        maxlength="100"
        aria-label="방 검색"
        placeholder="방 이름 또는 소개 검색"
      />
      <form @submit.prevent="openInvite">
        <input
          v-model="invite"
          aria-label="초대 코드 또는 링크"
          placeholder="초대 코드 또는 링크"
          maxlength="500"
        />
        <button class="quiet-button" type="submit" :disabled="joining || !invite.trim()">
          초대로 입장
        </button>
      </form>
    </div>
    <div class="room-categories" role="group" aria-label="카테고리">
      <button
        type="button"
        :aria-pressed="category === ''"
        data-room-category=""
        @click="category = ''"
      >
        전체
      </button>
      <button
        v-for="(label, code) in ROOM_CATEGORY_LABELS"
        :key="code"
        type="button"
        :aria-pressed="category === code"
        :data-room-category="label"
        @click="category = code"
      >
        {{ label }}
      </button>
    </div>
    <p v-if="entryError" class="hint" role="alert">{{ entryError }}</p>
    <ul class="room-cards">
      <li v-for="room in list" :key="room.id" class="room-card" :data-room="room.id">
        <div class="room-card-head">
          <span class="room-tag">{{ ROOM_CATEGORY_LABELS[room.category] }}</span>
          <strong>{{ room.name }}</strong>
          <span v-if="isInside(room)" class="room-inside">입장 중</span>
          <span v-if="room.passwordProtected" class="room-lock" title="비밀번호 방">비밀번호</span>
        </div>
        <p class="room-card-text">{{ room.description }}</p>
        <dl class="room-card-meta">
          <div>
            <dt>하루 목표</dt>
            <dd>{{ room.goalMinutes / 60 }}시간</dd>
          </div>
          <div>
            <dt>수련 중</dt>
            <dd class="room-live">{{ room.studyingCount }}명</dd>
          </div>
          <div>
            <dt>인원</dt>
            <dd>{{ room.memberCount }}/{{ room.capacity }}명</dd>
          </div>
        </dl>
        <button
          class="quiet-button room-enter"
          type="button"
          :disabled="joining || isFull(room)"
          :aria-label="room.name + (isInside(room) ? ' 방 보기' : ' 입장')"
          @click="enterRoom(room)"
        >
          {{ isFull(room) ? '정원 마감' : isInside(room) ? '방 보기' : '입장' }}
        </button>
      </li>
    </ul>
    <p v-if="loading" class="hint" role="status">방 목록을 불러오는 중이에요.</p>
    <div v-else-if="error" class="hint" role="alert">
      {{ error }} <button type="button" class="quiet-button" @click="retry++">다시 시도</button>
    </div>
    <p v-else-if="!list.length" class="hint">
      {{ emptyMessage }}
    </p>
  </section>
</template>
