<script setup>
// 합동 수련방: 나의 영상 공유 상태와 초대, 멤버 연결 상태 예시로 가는 길
import { computed } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const auth = useAuthStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const nickname = computed(() => auth.user?.nickname || '청연')
</script>

<template>
  <div class="room-member-line">
    <strong>{{ nickname }} (나)</strong>
    <span data-room-sharing>{{ rooms.sharing ? '영상 공유 켜짐 (예시)' : '영상 공유 꺼짐' }}</span>
    <button
      class="side-text-button"
      type="button"
      data-open="together-consent"
      :disabled="!room"
      @click="yard.openPanel('together-consent', { key: room.id })"
    >
      공유 설정
    </button>
  </div>
  <div class="side-inline-links">
    <button
      class="side-text-button"
      type="button"
      data-open="together-invite"
      :disabled="!room"
      @click="yard.openPanel('together-invite', { key: room.id })"
    >
      초대 보기 ›
    </button>
    <button
      class="side-text-button"
      type="button"
      data-open="together-reference"
      data-key="32"
      @click="yard.openPanel('together-reference', { key: '32' })"
    >
      멤버 및 연결 상태 예시 ›
    </button>
  </div>
  <button
    class="side-text-button account-back"
    type="button"
    data-open="together"
    @click="yard.openPanel('together')"
  >
    ‹ 문파
  </button>
</template>
