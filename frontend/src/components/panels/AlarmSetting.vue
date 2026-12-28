<script setup>
// 이 기기에서 일정 알림을 받을지 정하는 설정
import { useAlarmSetting } from '@/composables/useAlarmSetting'

const NOTES = {
  install: '아이폰은 공유 버튼 → ‘홈 화면에 추가’로 설치한 앱에서 켤 수 있어요.',
  unsupported: '이 브라우저에서는 알림을 받을 수 없어요.',
  denied: '휴대폰이나 브라우저 설정에서 화산열공의 알림을 허용해 주세요.',
}
const { status, saving, error, change } = useAlarmSetting()

/** 1. 권한을 거절하면 스위치가 다시 꺼진 상태로 돌아가게 함 */
async function toggle(event) {
  const input = event.target
  await change(input.checked)
  input.checked = status.value === 'on'
}
</script>

<template>
  <section class="settings-group" aria-labelledby="settings-alarm-title">
    <h3 id="settings-alarm-title">알림</h3>
    <label class="settings-row">
      <span>일정 알림</span>
      <input
        type="checkbox"
        role="switch"
        name="eventAlarm"
        :checked="status === 'on'"
        :disabled="saving || status in NOTES"
        aria-describedby="settings-alarm-note"
        @change="toggle"
      />
    </label>
    <p id="settings-alarm-note" class="hint">
      {{ NOTES[status] ?? '일정 시작 10분 전에 앱을 닫아도 이 기기로 알려 드려요.' }}
    </p>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
  </section>
</template>
