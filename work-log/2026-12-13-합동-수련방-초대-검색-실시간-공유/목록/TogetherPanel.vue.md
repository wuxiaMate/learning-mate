# TogetherPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherPanel.vue)

검색 입력을 250밀리초 모아서 전송하고 이전 요청을 취소한다. 로그인 후 초대와 기존 참여 복귀를 구분한다.

## 주요 구현

```vue
<script setup>
// 문파: 카테고리로 방을 고르고, 방마다 하루 목표·인원·수련 중 인원·잠금 여부를 보여 줌
// 수정
import { onMounted, onScopeDispose, ref, watch } from 'vue'
import { ROOM_CATEGORY_LABELS, joinRoom, listRooms, resolveInvite } from '@/api/rooms'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
// 기존 구현 생략
const entryError = ref('')
const entryController = new AbortController()
onScopeDispose(() => entryController.abort())

// 수정
const search = ref('')
const query = ref('')
const invite = ref(sessionStorage.getItem('room-invite') || '')
let restore = !invite.value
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
  restore = false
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
// 수정
  [category, retry, query],
  async ([requestedCategory], _, onCleanup) => {
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    loading.value = true
    error.value = ''
    list.value = []
    total.value = 0
    try {
// 수정
      const directory = await listRooms(requestedCategory, controller.signal, query.value)
      if (controller.signal.aborted) return
      list.value = directory.rooms
      total.value = directory.totalCount
// 수정
      if (restore) {
        restore = false
        const current = directory.rooms.find(
          (room) => room.member && room.id === directory.activeRoomId,
        )
        if (current) await enterRoom(current)
      }
    } catch (cause) {
      if (!controller.signal.aborted)
        error.value = errorMessage(cause, '방 목록을 불러오지 못했어요.')
    } finally {
// 기존 구현 생략
async function enterRoom(room) {
  if (joining.value) return
  entryError.value = ''
// 기존 구현 생략
      joining.value = false
    }
    return
  }
// 수정
  if (entryRoom.directoryOnly) {
    yard.openPanel('together-join', { key: room.id })
    return
  }
  const seat = rooms.myProfile(entryRoom)
  if (seat) {
    rooms.enter(entryRoom, { ...seat, display: 'pet', cameraAgreed: false })
    yard.openPanel('together-room', { key: room.id })
// 기존 구현 생략
function isFull(room) {
  return room.memberCount >= room.capacity && !room.member
}
</script>
<!-- 기존 구현 생략 -->
<template>
<!-- 기존 구현 생략 -->
      >
        + 방 만들기
      </button>
    </header>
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
<!-- 기존 구현 생략 -->
    <div v-else-if="error" class="hint" role="alert">
      {{ error }} <button type="button" class="quiet-button" @click="retry++">다시 시도</button>
    </div>
    <p v-else-if="!list.length" class="hint">
      {{
        query
          ? '검색 결과가 없어요. 검색어나 카테고리를 바꿔 보세요.'
          : '이 카테고리에는 아직 방이 없어요. 첫 방을 만들어 보세요.'
      }}
    </p>
  </section>
</template>
```
