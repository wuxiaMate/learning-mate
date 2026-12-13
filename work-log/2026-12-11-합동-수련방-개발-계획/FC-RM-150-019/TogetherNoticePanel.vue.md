# TogetherNoticePanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherNoticePanel.vue)

공지 아래에서 공백 답변 입력을 제한하고 가시 답변은 서버 데이터로 갱신한다. 삭제 동작은 작성자와 방장에게 표시한다.

```javascript
function mayDeleteReply(item) {
  return serverRoom.value && (isOwner.value || item.mine)
}

function deleteReply(notice, item) {
  return updateBoard(
    () => deleteRoomNoticeReply(room.value.id, notice.id, item.id),
    '답변을 삭제하지 못했어요.',
  )
}
```
