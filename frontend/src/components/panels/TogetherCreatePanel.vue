<script setup>
// 방 만들기: 방 이름, 공개 범위, 최대 인원을 정하면 초대 코드와 링크를 발급해요.
import { ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
import { ROOM_NAME_MAX } from '@/lib/inputLimits'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const formElement = ref(null)
const nameInput = ref(null)
const name = ref('')
const visibility = ref('private')
const capacity = ref(5)

function create() {
  const trimmed = name.value.trim()
  nameInput.value.setCustomValidity(trimmed ? '' : '방 이름을 적어 주세요.')
  if (!formElement.value.reportValidity()) return
  const room = rooms.createRoom(
    { name: trimmed, visibility: visibility.value, capacity: capacity.value },
    journal.focusToday(),
  )
  yard.openPanel('together-invite', { key: room.id })
}
</script>

<template>
  <form
    id="room-create-form"
    ref="formElement"
    class="panel-form"
    novalidate
    @submit.prevent.stop="create"
  >
    <label class="schedule-field"
      >방 이름<input
        ref="nameInput"
        v-model="name"
        name="name"
        :maxlength="ROOM_NAME_MAX"
        required
        @input="nameInput.setCustomValidity('')"
    /></label>
    <div class="side-form-line two">
      <label class="schedule-field"
        >공개 범위
        <select v-model="visibility" name="visibility">
          <option value="private">초대 전용</option>
          <option value="public">공개</option>
        </select>
      </label>
      <label class="schedule-field"
        >최대 인원
        <input v-model.number="capacity" name="capacity" type="number" min="2" max="20" required />
      </label>
    </div>
    <div class="schedule-actions">
      <button
        class="quiet-button"
        type="button"
        data-open="together"
        @click="yard.openPanel('together')"
      >
        취소
      </button>
      <button class="primary" type="submit">방 만들기</button>
    </div>
  </form>
</template>
