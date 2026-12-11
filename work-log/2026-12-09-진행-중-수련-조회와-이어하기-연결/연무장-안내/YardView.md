# YardView.vue

[원본 파일](../../../frontend/src/views/YardView.vue)

## 역할과 변경 내용

연무장에 처음 들어오면 서버에서 활성 수련을 조회하며, 나갈 때 진행 중인 조회 결과를 무시한다. 조회 중에는 수련 진입 버튼을 잠근다.

## 핵심 코드

```html
<!-- 수정 또는 추가 -->
<script setup>
// 화산문파 수련장 (연무장). 풍경과 무인을 가운데 두고 조작은 가장자리로 모았어요.
// 기능은 정중앙 두루마리에서 열고, 폐관 수련·운기 조식 중에는 고른 장소를 브라우저 가득 띄워요.
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { playTrainingAmbience } from '@/lib/ambience'
import { images, staticPlaces } from '@/lib/assets'

<!-- ... 기존 구현 생략 -->

async function onPanelClosed(target) {
  await nextTick()
  if (
    training.sceneActive &&
    training.session &&
    ['prepare', 'breathing', 'recovery'].includes(yard.panel.name)
  ) {
    sessionBar.value?.focusPrimary()
    return
  }
  if (target?.getClientRects().length) {
    target.focus({ preventScroll: true })
    return
  }
  const tab = navigation.value?.currentEntry()
  if (tab?.getClientRects().length) tab.focus({ preventScroll: true })
  else if (training.sceneActive && training.session) sessionBar.value?.focusPrimary()
  else prepareButton.value?.focus({ preventScroll: true })
}

<!-- ... 기존 구현 생략 -->

onMounted(() => {
  if (owner) void subjects.refresh()
  if (owner) void journal.refreshDailyGoals()
  if (owner && !training.sceneActive) void yard.checkTraining()
  focusDayTimer = window.setInterval(journal.syncFocusDay, 60_000)
  document.addEventListener('visibilitychange', journal.syncFocusDay)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', onPageHide)
  yardElement.value?.focus({ preventScroll: true })
})

onBeforeUnmount(() => {
  yard.cancelTrainingLookup()
  window.clearInterval(focusDayTimer)
  document.removeEventListener('visibilitychange', journal.syncFocusDay)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('pagehide', onPageHide)
  stopAmbience?.()
  stopAmbience = undefined
})

<!-- ... 기존 구현 생략 -->

        <button
          ref="prepareButton"
          class="primary enter-button"
          type="button"
          data-open="prepare"
          :disabled="yard.trainingLookup"
          @click="yard.openPanel('prepare')"
        >
          <span class="diamond" aria-hidden="true"></span>
          폐관 수련
        </button>
        <button
          class="quiet-button enter-button"
          type="button"
          data-open="breathing"
          :disabled="yard.trainingLookup"
          @click="yard.openPanel('breathing')"
        >
          운기 조식
        </button>
      </div>
```
