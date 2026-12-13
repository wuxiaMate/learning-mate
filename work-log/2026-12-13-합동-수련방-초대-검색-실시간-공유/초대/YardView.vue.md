# YardView.vue

[원본 파일](../../../frontend/src/views/YardView.vue)

연무장에 들어갈 때 보류된 초대가 있으면 문파를 열어 초대 확인을 이어간다.

## 주요 구현

```vue
<script setup>
// 기존 구현 생략
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { playTrainingAmbience } from '@/lib/ambience'
import { images, staticPlaces } from '@/lib/assets'
import { SERVICE_TIME_ZONE } from '@/lib/dates'
import { resolveEnvironment } from '@/lib/setup'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import CharacterStatus from '@/components/yard/CharacterStatus.vue'
import FocusLandscape from '@/components/yard/FocusLandscape.vue'
import PlanBoard from '@/components/yard/PlanBoard.vue'
import ScrollPanel from '@/components/yard/ScrollPanel.vue'
import SessionBar from '@/components/yard/SessionBar.vue'
import SpiritPet from '@/components/yard/SpiritPet.vue'
import YardNavigation from '@/components/yard/YardNavigation.vue'
// 기존 구현 생략
function onOffline() {
  training.pauseServerSession('OFFLINE', false)
}
// 기존 구현 생략
onMounted(() => {
  if (owner) void subjects.refresh()
  if (owner) void exams.refresh()
  if (owner) void journal.refreshDailyGoals()
// 수정
  if (owner && sessionStorage.getItem('room-invite')) yard.openPanel('together')
  else if (owner && !training.sceneActive) void yard.checkTraining()
  focusDayTimer = window.setInterval(journal.syncFocusDay, 60_000)
  sessionHeartbeat = window.setInterval(onOnline, 30_000)
  document.addEventListener('visibilitychange', onVisibilityChange)
  document.addEventListener('keydown', onKeydown)
// 기존 구현 생략
</script>
<!-- 기존 구현 생략 -->
<template>
<!-- 기존 구현 생략 -->
</template>
```
