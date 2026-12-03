<script setup>
// 문파: 방 이름, 인원, 입장 동작을 한 줄에서 보여 주고, 초대 코드와 링크는 한 입력 칸에서 받아요.
import { ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const invitation = ref('')
const invitationInput = ref(null)
const status = ref('')

// 방 목록으로 돌아오면 입장 상태를 비워요.
rooms.leave()

function enterRoom(room) {
  if (room.private) invitationInput.value?.focus()
  else yard.openPanel('together-consent', { key: room.id })
}

function join() {
  const result = rooms.findInvitation(invitation.value, journal.focusToday())
  if (result.error) status.value = result.error
  else yard.openPanel('together-consent', { key: result.room.id })
}
</script>

<template>
  <section class="room-list-view">
    <header class="side-section-heading">
      <h3>입장 가능한 방</h3>
      <button
        class="side-text-button"
        type="button"
        data-open="together-create"
        @click="yard.openPanel('together-create')"
      >
        + 방 만들기
      </button>
    </header>
    <ul class="side-list room-list">
      <li v-for="room in rooms.rooms" :key="room.id" class="room-list-row">
        <strong>{{ room.name }}</strong>
        <span class="room-list-status">{{ room.status }}</span>
        <span class="room-list-count">{{ room.count }}/{{ room.capacity }}명</span>
        <button
          class="side-text-button"
          type="button"
          :aria-label="room.name + ' ' + (room.private ? '코드 입력' : '입장')"
          @click="enterRoom(room)"
        >
          {{ room.private ? '코드 입력' : '입장' }}
        </button>
      </li>
    </ul>
  </section>
  <form id="room-join-form" class="room-invitation" @submit.prevent.stop="join">
    <label class="schedule-field"
      >초대 코드 또는 링크
      <input
        ref="invitationInput"
        v-model="invitation"
        name="invitation"
        placeholder="예) HWZ-24X"
        autocomplete="off"
        maxlength="240"
        required
        @input="status = ''"
      />
    </label>
    <button class="quiet-button" type="submit">입장</button>
    <p class="hint" role="status" :hidden="!status">{{ status }}</p>
  </form>
</template>
