# YardView.vue

단축키와 화면 복귀를 처리하고 하트비트에 자동 종료 상태가 확인되면 결과를 조회한다. [원본 파일](../../../frontend/src/views/YardView.vue)

```vue
<!-- 수정 -->

// 수련 중에는 Space로 일시정지·재개, Esc로 출관(마치기) 확인을 열어요.
function onKeydown(event) {
  if (!training.session || yard.panel.open || !training.sceneActive || event.repeat) return
  if (event.target.closest?.('input, textarea, select, [contenteditable="true"]')) return
  if (event.key.toLowerCase() === 'f' && !event.ctrlKey && !event.metaKey && !event.altKey) {
    event.preventDefault()
    training.focusView = !training.focusView
  }
  if (event.key === ' ' && !event.target.closest?.('button')) {
    event.preventDefault()
    training.togglePause()
  }

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->

function onVisibilityChange() {
  journal.syncFocusDay()
  if (document.hidden) training.pauseServerSession('HIDDEN')
  else void onOnline()
}

async function onOnline() {
  if (document.hidden) return
  const sessionId = training.session?.sessionId
  const status = await training.syncSessionEvents({ heartbeat: true })
  if (status === 'SESSION_ALREADY_ENDED' && training.session?.sessionId === sessionId) {
    await yard.checkTraining()
  }
}

function onOffline() {
  training.pauseServerSession('OFFLINE', false)

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
    class="yard"
    :class="{
      'focus-mode': training.sceneActive,
      'hide-incense': hideIncense,
      'timer-view': training.sceneActive && training.focusView,
    }"
    :aria-label="yardLabel"
    tabindex="-1"
  >

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
      />
      <p v-if="training.eventSyncMessage && !yard.panel.open" class="hint" role="status">
        {{ training.eventSyncMessage }}
      </p>
      <p v-if="yard.setupNotice && !yard.panel.open" class="hint" role="status">
        {{ yard.setupNotice }}
      </p>
      <p v-if="yard.recoveryError && !yard.panel.open" class="hint" role="alert">
        {{ yard.recoveryError }}
      </p>
    </footer>
```
