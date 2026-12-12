# SettingsPanel.vue

[원본 파일](../../../frontend/src/components/panels/SettingsPanel.vue)

탈퇴 확인 창에서 멤버십 종료를 안내하고, 성공 후 탈퇴 계정으로 열린 수련방 상태를 비운다. 확인을 취소하면 누른 버튼으로 초점을 돌려준다.

```javascript
function focusAccountTrigger() {
  const trigger = accountAction.value === 'withdraw' ? withdrawalTrigger.value : logoutTrigger.value
  trigger?.focus({ preventScroll: true })
}

// logout()의 성공 처리에서 계정 상태에 따라 방 상태를 갱신한다.
if (accountAction.value === 'withdraw') rooms.clearWithdrawnAccount()
else rooms.leave()
```
