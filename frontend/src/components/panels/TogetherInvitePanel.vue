<script setup>
// 방 초대: 초대 코드와 링크를 복사하고, 내가 만든 방이면 새 코드를 발급해요.
import { computed, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { INVITE_BASE, useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const link = computed(() => (room.value ? INVITE_BASE + room.value.code : ''))
const codeInput = ref(null)
const linkInput = ref(null)
const status = ref('')

async function copy(kind) {
  const field = kind === 'code' ? codeInput.value : linkInput.value
  try {
    await navigator.clipboard.writeText(field.value)
    status.value = '복사했어요.'
  } catch {
    if (!field.isConnected) return
    field.select()
    status.value = '선택된 내용을 직접 복사해 주세요.'
  }
}

function reissue() {
  rooms.reissue(room.value, journal.focusToday())
  status.value = '새 초대를 발급했어요.'
}
</script>

<template>
  <p class="task-name" data-room-name>{{ room?.name ?? '' }}</p>
  <div class="room-invite-copy">
    <label class="schedule-field"
      >초대 코드<input ref="codeInput" name="code" readonly :value="room?.code ?? ''"
    /></label>
    <button class="side-text-button" type="button" data-room-copy="code" @click="copy('code')">
      코드 복사
    </button>
    <label class="schedule-field"
      >초대 링크<input ref="linkInput" name="link" readonly :value="link"
    /></label>
    <button class="side-text-button" type="button" data-room-copy="link" @click="copy('link')">
      링크 복사
    </button>
  </div>
  <p class="hint" role="status" :hidden="!status">{{ status }}</p>
  <div class="schedule-actions">
    <button
      class="side-text-button"
      type="button"
      data-room-new-code
      :hidden="!room?.owned"
      @click="reissue"
    >
      새 코드 발급
    </button>
    <button
      class="side-text-button"
      type="button"
      data-open="together"
      @click="yard.openPanel('together')"
    >
      문파로
    </button>
    <button
      class="primary"
      type="button"
      data-open="together-consent"
      :disabled="!room"
      @click="yard.openPanel('together-consent', { key: room.id })"
    >
      방 입장
    </button>
  </div>
</template>
