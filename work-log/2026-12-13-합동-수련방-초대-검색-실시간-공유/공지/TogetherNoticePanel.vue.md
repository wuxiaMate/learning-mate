# TogetherNoticePanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherNoticePanel.vue)

공지 시각을 기준으로 최신순 정렬하고 고정 글 모아보기를 제공한다. 기존 답변 순서와 고정·해제 권한은 유지한다.

## 주요 구현

```vue
<script setup>
// 기존 구현 생략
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
import { useRoomMediaStore } from '@/stores/roomMedia'
import { useYardStore } from '@/stores/yard'
// 기존 구현 생략
const details = computed(() => {
  if (!serverRoom.value) {
    const local = room.value
// 기존 구현 생략
    category: ROOM_CATEGORY_LABELS[summary.category],
    goalHours: summary.goalMinutes / 60,
    owner: hostNickname,
    nicknameRule,
// 수정
    notices: [...notices].sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt)),
  }
})
const formatTime = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'short',
// 기존 구현 생략
function deleteReply(notice, item) {
  return updateBoard(
    () => deleteRoomNoticeReply(room.value.id, notice.id, item.id),
// 기존 구현 생략
</script>
<!-- 기존 구현 생략 -->
<template>
<!-- 기존 구현 생략 -->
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
<!-- 기존 구현 생략 -->
</template>
```
