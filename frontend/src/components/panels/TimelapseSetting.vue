<script setup>
import { ref } from 'vue'
import { setTimelapseEnabled, timelapseEnabled } from '@/lib/timelapse'

const enabled = ref(timelapseEnabled())
const error = ref('')

function change(event) {
  try {
    setTimelapseEnabled(event.target.checked)
    enabled.value = event.target.checked
    error.value = ''
    if (enabled.value) void navigator.storage?.persist?.().catch(() => {})
  } catch {
    event.target.checked = enabled.value
    error.value = '이 브라우저에 촬영 설정을 저장하지 못했어요.'
  }
}
</script>

<template>
  <section class="settings-group settings-timelapse" aria-labelledby="settings-timelapse-title">
    <h3 id="settings-timelapse-title">타임랩스</h3>
    <label class="settings-row">
      <span>타임랩스 촬영</span>
      <input type="checkbox" :checked="enabled" @change="change" />
    </label>
    <p v-if="enabled" class="hint">영상은 이 기기에만 저장돼요.</p>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
  </section>
</template>
