# 연무장과 수련 화면 전환

[원본 frontend/src/views/YardView.vue](../../../frontend/src/views/YardView.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

상태와 동기화를 유지하면서 홈과 수련 조작부를 교대한다. WebKit에서 닫은 뒤 돌아올 버튼에 초점을 준다.

## 핵심 코드

```vue
<!-- 수정 · 연무장과 수련 화면 전환 -->
<script setup>
// ... 기존 구현 생략
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { playTrainingAmbience } from '@/lib/ambience'
import { useYardBack } from '@/lib/yardBack'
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
import ScrollPanel from '@/components/yard/ScrollPanel.vue'
import SessionBar from '@/components/yard/SessionBar.vue'
import SpiritPet from '@/components/yard/SpiritPet.vue'
import YardNavigation from '@/components/yard/YardNavigation.vue'

const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const subjects = useSubjectStore()
const training = useTrainingStore()
const yard = useYardStore()
useYardBack(yard, training)
// ... 기존 구현 생략
function focusTrigger(event) {
  const button = event.target.closest('button')
  if (!button || event.button !== 0) return
  event.preventDefault()
  button.focus({ preventScroll: true })
}
// ... 기존 구현 생략
</script>

<template>
  <main
    ref="yardElement"
    class="yard"
    :class="{
      'focus-mode': training.sceneActive,
      'hide-incense': hideIncense,
      'timer-view': training.sceneActive && training.focusView,
    }"
    @mousedown.capture="focusTrigger"
    :aria-label="yardLabel"
    tabindex="-1"
  >
    <div v-show="!training.sceneActive" class="world" aria-hidden="true">
      <div class="land"></div>
      <div class="floor"></div>
      <div class="plum"></div>
      <div class="shadow"></div>
      <img class="hero" :src="images.trainee" alt="" />
    </div>
<!-- ... 기존 구현 생략 -->
    <header class="yard-top" :hidden="training.sceneActive">
      <CharacterStatus />
      <button
        class="yard-settings"
        type="button"
        aria-label="설정"
        @click="yard.openPanel('settings')"
      >
        <img src="@/assets/icons/gear.png" alt="" />
      </button>
    </header>

    <button
      v-if="!training.sceneActive"
      type="button"
      class="room-sign"
      @click="yard.openPanel('together')"
    >
      합동 수련방
    </button>
    <YardNavigation v-if="!training.sceneActive" ref="navigation" />
<!-- ... 기존 구현 생략 -->
  <ScrollPanel @closed="onPanelClosed" />
</template>
```
