<script setup>
import { onScopeDispose, ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { listRoomActivities } from '@/api/rooms'

const props = defineProps({
  roomId: { type: String, required: true },
  revision: { type: Number, required: true },
})

const details = ref(null)
const items = ref([])
const nextBeforeId = ref(null)
const loading = ref(false)
const error = ref('')
const controller = new AbortController()
const formatTime = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Seoul',
})
onScopeDispose(() => controller.abort())

const memberActions = {
  MEMBER_JOINED: '멤버가 되었어요.',
  MEMBER_QUIT: '방을 그만뒀어요.',
  JOINED: '입장했어요.',
  LEFT: '나갔어요.',
  SHARE_ON: '영상 공유를 켰어요.',
  SHARE_OFF: '영상 공유를 껐어요.',
  DISCONNECTED: '연결이 종료됐어요.',
  RECONNECTED: '다시 연결했어요.',
  NOTICE_POSTED: '공지를 올렸어요.',
}

const roomActions = {
  ROOM_CREATED: '방이 만들어졌어요.',
  HOST_CHANGED: '방장이 바뀌었어요.',
  ROOM_UPDATED: '방 설정이 바뀌었어요.',
  ROOM_CLOSED: '방이 닫혔어요.',
}

function message(item) {
  const action = memberActions[item.type]
  if (action) return `${item.nickname ? item.nickname + '님이' : '멤버가'} ${action}`
  return roomActions[item.type] ?? '방 활동이 기록됐어요.'
}

async function load(beforeId) {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    const page = await listRoomActivities(props.roomId, beforeId, controller.signal)
    if (controller.signal.aborted) return
    items.value = beforeId ? [...items.value, ...page.items] : page.items
    nextBeforeId.value = page.nextBeforeId
  } catch (cause) {
    if (!controller.signal.aborted)
      error.value = errorMessage(cause, '방 활동을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function onToggle() {
  if (details.value.open) load()
}

watch(
  () => props.revision,
  () => {
    if (details.value?.open) load()
  },
)
</script>

<template>
  <details ref="details" class="room-activity" @toggle="onToggle">
    <summary>방 활동</summary>
    <p v-if="error" class="hint" role="alert">
      {{ error }}
      <button type="button" class="quiet-button" @click="load()">다시 시도</button>
    </p>
    <p v-else-if="!loading && !items.length" class="hint">아직 기록된 활동이 없어요.</p>
    <ol v-if="items.length">
      <li v-for="item in items" :key="item.id">
        <time class="hint" :datetime="item.occurredAt">{{
          formatTime.format(new Date(item.occurredAt))
        }}</time>
        {{ message(item) }}
      </li>
    </ol>
    <button
      v-if="nextBeforeId"
      type="button"
      class="quiet-button"
      :disabled="loading"
      @click="load(nextBeforeId)"
    >
      이전 활동 더 보기
    </button>
  </details>
</template>
