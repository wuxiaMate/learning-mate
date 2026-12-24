<script setup>
// 방 소개와 공지: 방 정보·닉네임 규칙, 방장 공지 작성, 공지마다 멤버 답변
import { computed, reactive, ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import {
  createRoomNotice,
  createRoomNoticeReply,
  deleteRoomNotice,
  deleteRoomNoticeReply,
  getRoomNotices,
  ROOM_CATEGORY_LABELS,
  updateRoomNoticePin,
} from '@/api/rooms'
import { PANEL_PROPS } from '@/lib/panel'
import { COMMON_NICKNAME_RULES, ROOM_NOTICE_MAX, useRoomsStore } from '@/stores/rooms'
import { useRoomConnectionsStore } from '@/stores/roomConnections'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()
const connections = useRoomConnectionsStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const serverRoom = computed(() => room.value?.directoryOnly)
const board = ref(null)
const loading = ref(false)
const error = ref('')
const retry = ref(0)
const saving = ref(false)
const mutationError = ref('')

watch(
  [
    () => (serverRoom.value ? room.value.id : null),
    retry,
    () => connections.statusOf(props.itemKey).rosterRevision,
  ],
  async ([id], [lastId] = [], onCleanup) => {
    if (id !== lastId) board.value = null
    error.value = ''
    loading.value = Boolean(id) && !board.value
    if (!id) return
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    try {
      const result = await getRoomNotices(id, controller.signal)
      if (!controller.signal.aborted) board.value = result
    } catch (cause) {
      if (!controller.signal.aborted)
        error.value = errorMessage(cause, '방 소개와 공지를 불러오지 못했어요.')
    } finally {
      if (!controller.signal.aborted) loading.value = false
    }
  },
  { immediate: true },
)

const details = computed(() => {
  if (!serverRoom.value) {
    const local = room.value
    return (
      local && {
        ...local,
        memberCount: rooms.memberCount(local),
        passwordProtected: !!local.password,
      }
    )
  }
  if (!board.value) return null
  const { room: summary, hostNickname, nicknameRule, notices } = board.value
  return {
    ...summary,
    category: ROOM_CATEGORY_LABELS[summary.category],
    goalHours: summary.goalMinutes / 60,
    owner: hostNickname,
    nicknameRule,
    notices: [...notices].sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt)),
  }
})
const formatTime = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Seoul',
})
const mine = computed(() => rooms.myProfile(room.value))
const isOwner = computed(() => (serverRoom.value ? board.value?.owned : room.value?.owned))
const draft = ref('')
const replies = reactive({})

function stamp() {
  const now = new Date()
  const day = '일월화수목금토'[now.getDay()]
  return `${now.getMonth() + 1}.${now.getDate()} (${day}) ${now.toTimeString().slice(0, 5)}`
}

/**
 * 공지 올리기 (방장만)
 * 1. 빈 내용이면 무시
 * 2. 맨 위에 새 공지 추가 후 입력 비움
 */
async function updateBoard(action, fallback) {
  if (saving.value) return false
  saving.value = true
  mutationError.value = ''
  try {
    board.value = await action()
    retry.value++
    return true
  } catch (cause) {
    mutationError.value = errorMessage(cause, fallback)
    retry.value++
    return false
  } finally {
    saving.value = false
  }
}

async function post() {
  const text = draft.value.trim()
  if (!text || !isOwner.value) return
  if (serverRoom.value) {
    const posted = await updateBoard(
      () => createRoomNotice(room.value.id, text),
      '공지를 올리지 못했어요.',
    )
    if (posted) draft.value = ''
    return
  }
  rooms.addNotice(room.value, mine.value?.nickname ?? room.value.owner, text, stamp())
  draft.value = ''
}

function togglePin(notice) {
  return updateBoard(
    () => updateRoomNoticePin(room.value.id, notice.id, !notice.pinned, notice.version),
    '공지 고정 상태를 바꾸지 못했어요.',
  )
}

function deleteNotice(notice) {
  return updateBoard(
    () => deleteRoomNotice(room.value.id, notice.id, notice.version),
    '공지를 삭제하지 못했어요.',
  )
}

/**
 * 답변 달기
 * 1. 빈 답변이면 무시
 * 2. 방 안 닉네임으로 공지 아래에 답변 추가 후 입력 비움
 */
async function reply(notice) {
  const text = (replies[notice.id] ?? '').trim()
  if (!text) return
  if (serverRoom.value) {
    const posted = await updateBoard(
      () => createRoomNoticeReply(room.value.id, notice.id, text),
      '답변을 등록하지 못했어요.',
    )
    if (posted) replies[notice.id] = ''
    return
  }
  rooms.addReply(notice, mine.value?.nickname ?? '청연', text)
  replies[notice.id] = ''
}

function mayDeleteReply(item) {
  return serverRoom.value && (isOwner.value || item.mine)
}

function deleteReply(notice, item) {
  return updateBoard(
    () => deleteRoomNoticeReply(room.value.id, notice.id, item.id),
    '답변을 삭제하지 못했어요.',
  )
}
</script>

<template>
  <p v-if="loading" class="hint" role="status">방 소개와 공지를 불러오는 중이에요.</p>
  <p v-else-if="error && !details" class="hint" role="alert">
    {{ error }}
    <button type="button" class="quiet-button" @click="retry += 1">다시 시도</button>
    <button
      type="button"
      class="quiet-button"
      @click="yard.openPanel('together-room', { key: room.id })"
    >
      ‹ 수련방으로
    </button>
  </p>
  <div v-else-if="details" class="room-board">
    <aside class="room-board-info">
      <section>
        <h3>방 소개</h3>
        <p>{{ details.description || '아직 소개가 없어요.' }}</p>
      </section>
      <dl class="room-board-meta">
        <div>
          <dt>카테고리</dt>
          <dd>{{ details.category }}</dd>
        </div>
        <div>
          <dt>하루 목표</dt>
          <dd>{{ details.goalHours }}시간</dd>
        </div>
        <div>
          <dt>인원</dt>
          <dd>{{ details.memberCount }}/{{ details.capacity }}명</dd>
        </div>
        <div>
          <dt>방장</dt>
          <dd>{{ details.owner }}</dd>
        </div>
        <div>
          <dt>입장</dt>
          <dd>{{ details.passwordProtected ? '비밀번호' : '누구나' }}</dd>
        </div>
      </dl>
      <section class="room-rules">
        <h3>닉네임 규칙</h3>
        <ol>
          <li v-if="details.nicknameRule" class="room-rule-own">{{ details.nicknameRule }}</li>
          <li v-for="rule in COMMON_NICKNAME_RULES" :key="rule">{{ rule }}</li>
        </ol>
      </section>
    </aside>

    <section class="room-board-notices" aria-labelledby="room-notices-title">
      <header class="side-section-heading">
        <h3 id="room-notices-title">공지와 답변</h3>
        <small>{{ details.notices.length }}개</small>
      </header>
      <p v-if="mutationError" class="hint" role="alert">{{ mutationError }}</p>
      <p v-if="error" class="hint" role="alert">
        {{ error }}
        <button type="button" class="quiet-button" @click="retry += 1">다시 시도</button>
      </p>
      <form v-if="isOwner" class="room-notice-compose" @submit.prevent.stop="post">
        <label class="schedule-field">
          <span>멤버에게 알릴 공지 <small>(방장)</small></span>
          <textarea
            v-model="draft"
            name="notice"
            rows="3"
            :maxlength="ROOM_NOTICE_MAX"
            placeholder="모의고사 일정, 방 규칙 변경처럼 모두가 알아야 할 내용을 적어 주세요."
          ></textarea>
        </label>
        <button class="primary" type="submit" :disabled="saving || !draft.trim()">
          공지 올리기
        </button>
      </form>
      <details v-if="details.notices.some((item) => item.pinned)" class="room-pins">
        <summary>고정 공지 모아보기</summary>
        <p v-for="item in details.notices.filter((notice) => notice.pinned)" :key="item.id">
          {{ item.text }}
        </p>
      </details>
      <ol class="room-notices">
        <li
          v-for="notice in details.notices"
          :key="notice.id"
          class="room-notice"
          :data-notice="notice.id"
        >
          <p class="room-notice-head">
            <span v-if="notice.pinned" class="room-tag">고정</span>
            <strong>{{ notice.author }}</strong>
            <time v-if="notice.createdAt" :datetime="notice.createdAt">{{
              formatTime.format(new Date(notice.createdAt))
            }}</time>
            <time v-else>{{ notice.at }}</time>
          </p>
          <p class="room-notice-body">{{ notice.text }}</p>
          <div v-if="serverRoom && isOwner">
            <button
              type="button"
              class="quiet-button"
              :disabled="saving"
              @click="togglePin(notice)"
            >
              {{ notice.pinned ? '고정 해제' : '고정' }}
            </button>
            <button
              type="button"
              class="quiet-button"
              :disabled="saving"
              @click="deleteNotice(notice)"
            >
              공지 삭제
            </button>
          </div>
          <ul v-if="notice.replies.length" class="room-replies">
            <li v-for="(item, index) in notice.replies" :key="item.id ?? index">
              <strong>{{ item.author }}</strong>
              <span>{{ item.text }}</span>
              <button
                v-if="mayDeleteReply(item)"
                type="button"
                class="quiet-button"
                :disabled="saving"
                @click="deleteReply(notice, item)"
              >
                답변 삭제
              </button>
            </li>
          </ul>
          <form class="room-reply" @submit.prevent.stop="reply(notice)">
            <input
              v-model="replies[notice.id]"
              name="reply"
              maxlength="200"
              autocomplete="off"
              :aria-label="notice.author + ' 공지에 답변'"
              placeholder="답변 달기"
            />
            <button
              class="quiet-button"
              type="submit"
              :disabled="saving || !(replies[notice.id] ?? '').trim()"
            >
              답변
            </button>
          </form>
        </li>
      </ol>
      <p v-if="!details.notices.length" class="hint">아직 공지가 없어요.</p>
    </section>

    <div class="schedule-actions room-board-actions">
      <button
        class="quiet-button"
        type="button"
        data-open="together-room"
        @click="yard.openPanel('together-room', { key: room.id })"
      >
        ‹ 수련방으로
      </button>
    </div>
  </div>
</template>
