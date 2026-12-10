<script setup>
// 문파: 카테고리로 방을 고르고, 방마다 하루 목표·인원·수련 중 인원·잠금 여부를 보여 줌
import { computed, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { ROOM_CATEGORIES, useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()
const category = ref('')

rooms.leave()

const list = computed(() =>
  rooms.rooms.filter((room) => !category.value || room.category === category.value),
)

/**
 * 방 입장 버튼
 * 1. 이미 멤버인 방이면 바로 수련방으로 이동
 * 2. 아니면 입장 준비(비밀번호·닉네임·자리 모습)로 이동
 */
function enterRoom(room) {
  const seat = rooms.myProfile(rooms.getRoom(room.id))
  if (seat) {
    rooms.enter(room, seat)
    yard.openPanel('together-room', { key: room.id })
  } else yard.openPanel('together-join', { key: room.id })
}

function isFull(room) {
  return rooms.memberCount(room) >= room.capacity && !rooms.myProfile(room)
}
</script>

<template>
  <section class="room-list-view">
    <header class="side-section-heading">
      <h3>
        합동 수련방 <small>{{ list.length }}곳</small>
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
        v-for="item in ROOM_CATEGORIES"
        :key="item"
        type="button"
        :aria-pressed="category === item"
        :data-room-category="item"
        @click="category = item"
      >
        {{ item }}
      </button>
    </div>
    <ul class="room-cards">
      <li v-for="room in list" :key="room.id" class="room-card" :data-room="room.id">
        <div class="room-card-head">
          <span class="room-tag">{{ room.category }}</span>
          <strong>{{ room.name }}</strong>
          <span v-if="room.password" class="room-lock" title="비밀번호 방">비밀번호</span>
        </div>
        <p class="room-card-text">{{ room.description }}</p>
        <dl class="room-card-meta">
          <div>
            <dt>하루 목표</dt>
            <dd>{{ room.goalHours }}시간</dd>
          </div>
          <div>
            <dt>수련 중</dt>
            <dd class="room-live">{{ rooms.studyingCount(room) }}명</dd>
          </div>
          <div>
            <dt>인원</dt>
            <dd>{{ rooms.memberCount(room) }}/{{ room.capacity }}명</dd>
          </div>
        </dl>
        <button
          class="quiet-button room-enter"
          type="button"
          :disabled="isFull(room)"
          :aria-label="room.name + ' 입장'"
          @click="enterRoom(room)"
        >
          {{ isFull(room) ? '정원 마감' : '입장' }}
        </button>
      </li>
    </ul>
    <p v-if="!list.length" class="hint">이 카테고리에는 아직 방이 없어요. 첫 방을 만들어 보세요.</p>
  </section>
</template>
