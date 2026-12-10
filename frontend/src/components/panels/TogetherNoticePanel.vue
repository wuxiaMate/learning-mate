<script setup>
// 방 소개와 공지: 방 정보·닉네임 규칙, 방장 공지 작성, 공지마다 멤버 답변
import { computed, reactive, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { COMMON_NICKNAME_RULES, ROOM_NOTICE_MAX, useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const mine = computed(() => rooms.myProfile(room.value))
const isOwner = computed(() => Boolean(room.value?.owned))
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
function post() {
  const text = draft.value.trim()
  if (!text || !isOwner.value) return
  rooms.addNotice(room.value, mine.value?.nickname ?? room.value.owner, text, stamp())
  draft.value = ''
}

/**
 * 답변 달기
 * 1. 빈 답변이면 무시
 * 2. 방 안 닉네임으로 공지 아래에 답변 추가 후 입력 비움
 */
function reply(notice) {
  const text = (replies[notice.id] ?? '').trim()
  if (!text) return
  rooms.addReply(notice, mine.value?.nickname ?? '청연', text)
  replies[notice.id] = ''
}
</script>

<template>
  <div v-if="room" class="room-board">
    <aside class="room-board-info">
      <section>
        <h3>방 소개</h3>
        <p>{{ room.description || '아직 소개가 없어요.' }}</p>
      </section>
      <dl class="room-board-meta">
        <div>
          <dt>카테고리</dt>
          <dd>{{ room.category }}</dd>
        </div>
        <div>
          <dt>하루 목표</dt>
          <dd>{{ room.goalHours }}시간</dd>
        </div>
        <div>
          <dt>인원</dt>
          <dd>{{ rooms.memberCount(room) }}/{{ room.capacity }}명</dd>
        </div>
        <div>
          <dt>방장</dt>
          <dd>{{ room.owner }}</dd>
        </div>
        <div>
          <dt>입장</dt>
          <dd>{{ room.password ? '비밀번호' : '누구나' }}</dd>
        </div>
      </dl>
      <section class="room-rules">
        <h3>닉네임 규칙</h3>
        <ol>
          <li v-if="room.nicknameRule" class="room-rule-own">{{ room.nicknameRule }}</li>
          <li v-for="rule in COMMON_NICKNAME_RULES" :key="rule">{{ rule }}</li>
        </ol>
      </section>
    </aside>

    <section class="room-board-notices" aria-labelledby="room-notices-title">
      <header class="side-section-heading">
        <h3 id="room-notices-title">공지와 답변</h3>
        <small>{{ room.notices.length }}개</small>
      </header>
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
        <button class="primary" type="submit" :disabled="!draft.trim()">공지 올리기</button>
      </form>
      <ol class="room-notices">
        <li
          v-for="notice in room.notices"
          :key="notice.id"
          class="room-notice"
          :data-notice="notice.id"
        >
          <p class="room-notice-head">
            <span v-if="notice.pinned" class="room-tag">고정</span>
            <strong>{{ notice.author }}</strong>
            <time>{{ notice.at }}</time>
          </p>
          <p class="room-notice-body">{{ notice.text }}</p>
          <ul v-if="notice.replies.length" class="room-replies">
            <li v-for="(item, index) in notice.replies" :key="index">
              <strong>{{ item.author }}</strong>
              <span>{{ item.text }}</span>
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
            <button class="quiet-button" type="submit">답변</button>
          </form>
        </li>
      </ol>
      <p v-if="!room.notices.length" class="hint">아직 공지가 없어요.</p>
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
