# TogetherRoomPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherRoomPanel.vue)

현재 방장에게만 방 설정 폼을 노출하고 저장 이후 상세 화면을 갱신한다.

```vue
<template>
  <!-- ... 방 상세 생략 -->
  <RoomSettingsForm
    v-if="room.directoryOnly && room.owned"
    :room="room"
    @updated="loadSnapshot(true)"
  />
  <!-- ... 다른 방장 기능 생략 -->
</template>
```
