<script setup>
// 영상 공유: 입장 단계에서 카메라 영상 공유 여부를 골라요. 이미 들어간 방이면 공유를 켜고 꺼요.
import { computed, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const alreadyJoined = Boolean(room.value) && rooms.joinedRoom === room.value.id
const agreed = ref(false)

function back() {
  if (alreadyJoined) yard.openPanel('together-room', { key: room.value.id })
  else yard.openPanel('together')
}

function enter(share) {
  if (!room.value || (share && !agreed.value)) return
  rooms.enter(room.value, share)
  yard.openPanel('together-room', { key: room.value.id })
}
</script>

<template>
  <p class="task-name" data-room-name>{{ room?.name ?? '' }}</p>
  <p class="room-consent-note">
    영상을 공유하면 이번 합동 수련에 접속한 멤버가 내 카메라 영상을 볼 수 있어요. 방 안에서 언제든
    끌 수 있어요.
  </p>
  <label class="room-consent-check"
    ><input v-model="agreed" type="checkbox" /> 카메라 영상 공유에 동의해요</label
  >
  <div class="schedule-actions">
    <button
      class="side-text-button"
      type="button"
      :data-open="alreadyJoined ? 'together-room' : 'together'"
      @click="back"
    >
      {{ alreadyJoined ? '수련방으로' : '문파로' }}
    </button>
    <button class="quiet-button" type="button" data-room-enter="private" @click="enter(false)">
      {{ alreadyJoined ? '공유 끄기' : '영상 없이 입장' }}
    </button>
    <button
      class="primary"
      type="button"
      data-room-enter="share"
      :disabled="!agreed"
      @click="enter(true)"
    >
      {{ alreadyJoined ? '공유 켜기' : '공유하고 입장' }}
    </button>
  </div>
</template>
