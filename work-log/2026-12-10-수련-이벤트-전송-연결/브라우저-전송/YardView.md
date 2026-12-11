# YardView.vue

[원본 파일](../../../frontend/src/views/YardView.vue)

하트비트와 화면 숨김·온라인·오프라인·페이지 종료 핸들러를 연무장 생명주기에 연결하고 전송 오류를 표시한다.

```html
<!-- 수정 -->
<script setup>
// ... 기존 구현 생략
function onPageHide() {
  training.pauseServerSession('HIDDEN', false)
  training.save()
  void training.syncSessionEvents({ keepalive: true })
}

function onVisibilityChange() {
  journal.syncFocusDay()
  if (document.hidden) training.pauseServerSession('HIDDEN')
}

function onOnline() {
  if (!document.hidden) void training.syncSessionEvents({ heartbeat: true })
}

function onOffline() {
  training.pauseServerSession('OFFLINE', false)
}

onMounted(() => {
  if (owner) void subjects.refresh()
  if (owner) void exams.refresh()
  if (owner) void journal.refreshDailyGoals()
  if (owner && !training.sceneActive) void yard.checkTraining()
  focusDayTimer = window.setInterval(journal.syncFocusDay, 60_000)
  sessionHeartbeat = window.setInterval(onOnline, 30_000)
  document.addEventListener('visibilitychange', onVisibilityChange)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', onPageHide)
  window.addEventListener('online', onOnline)
  window.addEventListener('offline', onOffline)
  yardElement.value?.focus({ preventScroll: true })
})

onBeforeUnmount(() => {
  yard.cancelTrainingLookup()
  window.clearInterval(focusDayTimer)
  window.clearInterval(sessionHeartbeat)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('pagehide', onPageHide)
  window.removeEventListener('online', onOnline)
  window.removeEventListener('offline', onOffline)
  stopAmbience?.()
  stopAmbience = undefined
})
</script>

<template>
<!-- ... 기존 구현 생략 -->
      <p v-if="training.eventSyncMessage && !yard.panel.open" class="hint" role="status">
        {{ training.eventSyncMessage }}
      </p>
      <p v-if="yard.recoveryError && !yard.panel.open" class="hint" role="alert">
        {{ yard.recoveryError }}
      </p>
<!-- ... 기존 구현 생략 -->
</template>
```
