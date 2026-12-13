# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

현재 자리의 영상 스트림만 표시하고, 사용자가 방을 나가지 않고 영상 송출을 끌 수 있게 한다.

```vue
<template>
  <!-- ... 방과 자리 선언 생략 -->
  <RoomSeatAvatar
    :display="seat && seat.state !== 'offline' ? seat.display : 'empty'"
    :look="seat?.look"
    :stream="seat && media.roomId === room.id ? media.streamFor(seat.id, seat.me) : null"
    :state="seat?.state ?? 'offline'"
  />
  <!-- ... 영상 끄기와 자리 표시 생략 -->
</template>
```
