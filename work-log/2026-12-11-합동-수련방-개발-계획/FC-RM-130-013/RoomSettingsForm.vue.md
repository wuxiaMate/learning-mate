# RoomSettingsForm.vue

[원본 파일](../../../frontend/src/components/panels/RoomSettingsForm.vue)

현재 설정으로 편집을 시작하고 비밀번호 변경을 선택했을 때만 새 숫자를 요구한다.

```vue
<script setup>
// ... 입력과 검증 생략
async function submit() {
  // ... 저장 상태 확인 생략
  await updateRoomSettings(props.room.id, {
    // ... 이름과 목표, 정원 생략
    passwordAction: form.passwordAction,
    password: form.passwordAction === 'SET' ? form.password : null,
  }, controller.signal)
  // ... 오류와 저장 후 처리 생략
}
</script>
```
