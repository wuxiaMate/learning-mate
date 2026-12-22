<script setup>
// 화산문파 수련장 (연무장). 풍경과 무인을 가운데 두고 조작은 가장자리로 모았어요.
// 기능은 정중앙 두루마리에서 열고, 폐관 수련·운기 조식 중에는 고른 장소를 브라우저 가득 띄워요.
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { playTrainingAmbience } from '@/lib/ambience'
import { useRoomGate } from '@/lib/roomGate'
import { useYardBack } from '@/lib/yardBack'
import { staticPlaces } from '@/lib/assets'
import { realmImage, realmMotion, realmVideo } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { SERVICE_TIME_ZONE } from '@/lib/dates'
import { resolveEnvironment } from '@/lib/setup'
import { useAuthStore } from '@/stores/auth'
import { useExamStore } from '@/stores/exams'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useSubjectStore } from '@/stores/subjects'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import CharacterStatus from '@/components/yard/CharacterStatus.vue'
import FocusLandscape from '@/components/yard/FocusLandscape.vue'
import HomeLandscape from '@/components/yard/HomeLandscape.vue'
import MotionFigure from '@/components/yard/MotionFigure.vue'
import PlanBoard from '@/components/yard/PlanBoard.vue'
import RoomGate from '@/components/yard/RoomGate.vue'
import ScrollPanel from '@/components/yard/ScrollPanel.vue'
import SessionBar from '@/components/yard/SessionBar.vue'
import SpiritPet from '@/components/yard/SpiritPet.vue'
import YardNavigation from '@/components/yard/YardNavigation.vue'

const auth = useAuthStore()
// 초상과 같은 성장 정보를 구독해 보상 수령 직후 중앙 무인도 함께 교체한다.
const growth = useGrowthStore()
const heroMotion = computed(() => realmMotion(growth.stage))
const hero = ref(null)
const exams = useExamStore()
const journal = useJournalStore()
const rooms = useRoomsStore()
const subjects = useSubjectStore()
const training = useTrainingStore()
const yard = useYardStore()
useYardBack(yard, training)
const { phase: gatePhase, gateClass, gateTime, enter } = useRoomGate(yard, training)

// 기록과 진행 중인 수련은 로그인한 사용자마다 따로 저장해요.
const owner = String(auth.user?.id ?? '')
journal.load(owner)
if (!training.session) training.restore(owner)

const BOARD_STORAGE_KEY = 'yard-board-visible'

const yardElement = ref(null)
const yardTop = ref(null)
const yardTopHeight = ref(0)
// 상단 바는 문구 줄 수에 따라 높이가 달라져 수련 현황판이 실제 높이를 따라가게 한다.
const yardTopObserver = new ResizeObserver(([entry]) => {
  yardTopHeight.value = entry.target.offsetHeight
})
const boardVisible = ref(readBoardVisible())
const navigation = ref(null)
const sessionBar = ref(null)
let focusDayTimer
let sessionHeartbeat

const environment = computed(() => {
  const session = training.session
  if (!session) return null
  return resolveEnvironment(
    journal.settings,
    session.target === null ? 'breathing' : 'prepare',
    session.environment,
  )
})
const staticPlace = computed(() =>
  training.sceneActive && environment.value && staticPlaces[environment.value.place]
    ? environment.value.place
    : null,
)
const landscapeActive = computed(
  () => training.sceneActive && Boolean(environment.value) && !staticPlace.value,
)
const skyTime = computed(() => {
  const value = environment.value?.skyTime ?? 'cycle'
  return training.breathing && value === 'target' ? 'cycle' : value
})
const hideIncense = computed(
  () => training.sceneActive && Boolean(environment.value) && !environment.value.incense,
)
const yardLabel = computed(() =>
  training.sceneActive ? (training.breathing ? '운기 조식' : '폐관 수련') : '화산문파 수련장',
)

/**
 * 수련 현황판 표시 여부 복원
 * 1. 브라우저 저장소의 마지막 표시 상태 조회
 * 2. 저장소 접근 실패(비공개 창 등) 시 숨김 상태로 시작
 */
function readBoardVisible() {
  try {
    return localStorage.getItem(BOARD_STORAGE_KEY) === 'on'
  } catch {
    return false
  }
}

/**
 * 수련 현황판 켜기·끄기
 * 1. 표시 상태 반전
 * 2. 다음 방문에도 유지되도록 저장, 저장 실패는 무시
 */
function toggleBoard() {
  boardVisible.value = !boardVisible.value
  try {
    localStorage.setItem(BOARD_STORAGE_KEY, boardVisible.value ? 'on' : 'off')
  } catch {
    return
  }
}

function goalProgress() {
  const session = training.session
  return session?.target ? training.currentElapsed() / session.target : 0
}

// 수련 풍경을 띄우는 동안만 배경음을 들려줘요.
let stopAmbience
watch(
  () => [training.sceneActive, environment.value?.sound, environment.value?.volume],
  ([active, sound, volume]) => {
    stopAmbience?.()
    stopAmbience = active ? playTrainingAmbience(sound, volume) : undefined
  },
  { immediate: true },
)

async function visitYard() {
  training.visitYard()
  await nextTick()
  navigation.value?.focusTraining()
}

// WebKit은 탭한 버튼에 초점을 주지 않으므로 대화상자를 열기 전에 복귀 위치를 정한다.
function focusTrigger(event) {
  const button = event.target.closest('button')
  if (!button || event.button !== 0) return
  event.preventDefault()
  button.focus({ preventScroll: true })
}

// 입관·이어하기 뒤에는 수련 조작으로, 그 외에는 두루마리를 열었던 자리로 초점을 돌려요.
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
  else navigation.value?.focusTraining()
}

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
  if (event.key === 'Escape') {
    event.preventDefault()
    yard.openPanel('end')
  }
}

function onPageHide() {
  training.pauseServerSession('HIDDEN', false)
  training.save()
  void training.syncSessionEvents({ keepalive: true })
}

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
}

onMounted(() => {
  if (owner) void subjects.refresh()
  if (owner) void exams.refresh()
  if (owner) void journal.refreshDailyGoals()
  // 새로고침해도 입장해 있던 방의 자리가 끊기지 않게 한다. 실패하면 방을 열 때 다시 입장한다.
  if (owner) rooms.restoreEntries().catch(() => {})
  if (owner && sessionStorage.getItem('room-invite')) yard.openPanel('together')
  else if (owner && !training.sceneActive) void yard.checkTraining()
  focusDayTimer = window.setInterval(journal.syncFocusDay, 60_000)
  sessionHeartbeat = window.setInterval(onOnline, 30_000)
  document.addEventListener('visibilitychange', onVisibilityChange)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', onPageHide)
  window.addEventListener('online', onOnline)
  window.addEventListener('offline', onOffline)
  yardTopObserver.observe(yardTop.value)
  yardElement.value?.focus({ preventScroll: true })
})

onBeforeUnmount(() => {
  yardTopObserver.disconnect()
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
  <main
    ref="yardElement"
    class="yard"
    :class="[
      gateClass,
      {
        'focus-mode': training.sceneActive,
        'hide-incense': hideIncense,
        'timer-view': training.sceneActive && training.focusView,
      },
    ]"
    :style="{ '--gate-time': gateTime, '--yard-top-height': `${yardTopHeight}px` }"
    @mousedown.capture="focusTrigger"
    :aria-label="yardLabel"
    tabindex="-1"
  >
    <HomeLandscape v-if="!training.sceneActive" />
    <img
      v-for="(src, place) in staticPlaces"
      :key="place"
      class="focus-landscape static-landscape"
      :data-static-place="place"
      :src="src"
      alt=""
      :hidden="staticPlace !== place"
    />
    <FocusLandscape
      :active="landscapeActive"
      :place="environment?.place ?? 'plum'"
      :sky-time="skyTime"
      :timezone="SERVICE_TIME_ZONE"
      :progress="goalProgress"
    />

    <header ref="yardTop" class="yard-top" :hidden="training.sceneActive">
      <CharacterStatus />
      <button
        class="yard-settings yard-board-toggle"
        type="button"
        aria-label="수련 현황"
        aria-controls="yard-home-board"
        :aria-pressed="String(boardVisible)"
        @click="toggleBoard"
      >
        <img src="@/assets/icons/hwasan/alarm.webp" alt="" />
      </button>
      <button
        class="yard-settings"
        type="button"
        aria-label="설정"
        @click="yard.openPanel('settings')"
      >
        <img src="@/assets/icons/hwasan/settings.webp" alt="" />
      </button>
    </header>

    <!-- 무인과 소백이 같은 장면을 쓰면 말풍선과 입력창 사이에 함께 배치할 수 있다. -->
    <SpiritPet v-if="!training.sceneActive">
      <RoomGate @enter="enter" />
      <div class="shadow" aria-hidden="true"></div>
      <div v-if="growth.summary" class="hero" :data-realm="growth.stage.realm.code">
        <MotionFigure
          ref="hero"
          :key="growth.stage.realm.code"
          :still="realmImage(growth.stage.realm)"
          :idle="realmVideo(growth.stage.realm, 'idle')"
          :action="heroMotion.learned ? heroMotion.video : null"
        />
        <!-- 익힌 동작이 있을 때만 몸 부분을 누를 수 있게 해 옆의 소백과 간판을 가리지 않는다. -->
        <button
          v-if="heroMotion.learned"
          class="hero-touch"
          type="button"
          :aria-label="`${heroMotion.name} 동작 보기`"
          @click="hero?.play()"
        ></button>
      </div>
    </SpiritPet>

    <div v-if="!training.sceneActive && boardVisible" id="yard-home-board" class="yard-home-board">
      <PlanBoard />
    </div>

    <YardNavigation v-if="!training.sceneActive" ref="navigation" />

    <footer class="yard-bottom yard-dock">
      <SessionBar
        ref="sessionBar"
        :hidden="!training.sceneActive || !training.session"
        @visit-yard="visitYard"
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
    <div v-if="gatePhase" class="gate-veil" aria-hidden="true"></div>
  </main>

  <ScrollPanel :class="{ 'from-gate': gatePhase === 'inside' }" @closed="onPanelClosed" />
</template>
