# TogetherJoinPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherJoinPanel.vue)

입장 준비 폼을 재사용해 닉네임과 자리 옵션을 갱신하고 비밀번호 필드를 생략한다.

```vue
<script setup>
// ... 값 선언과 검증 생략
async function enter() {
  // ... 입력 검사 생략
  const result = editing
    ? await updateRoomSeat(room.value.id, {
        ...choice,
        participationId: room.value.participationId,
        version: seatVersion.value,
      }, controller.signal)
    : await joinRoom(room.value.id, { ...choice, password: locked.value ? form.password : null }, controller.signal)
  // ... 결과 반영 생략
}
</script>
```
