# TogetherNoticePanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherNoticePanel.vue)

서버가 반환한 방장 권한으로 공지 작성·고정·삭제 버튼을 표시하고 처리 중 중복 제출을 막는다.

```javascript
const isOwner = computed(() => (serverRoom.value ? board.value?.owned : room.value?.owned))
// ... 공지 폼과 서버 응답 처리 생략
function togglePin(notice) {
  return updateBoard(
    () => updateRoomNoticePin(room.value.id, notice.id, !notice.pinned, notice.version),
    '공지 고정 상태를 바꾸지 못했어요.',
  )
}
```
