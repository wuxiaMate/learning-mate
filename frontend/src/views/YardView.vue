<script setup>
// 화산문파 수련장 (연무장). 풍경과 무인을 가운데 두고 조작은 가장자리로 모았어요.
// 기능은 정중앙 두루마리에서 열고, 폐관 수련·운기 조식 중에는 고른 장소를 브라우저 가득 띄워요.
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

const auth = useAuthStore()
const exams = useExamStore()
const journal = useJournalStore()
const subjects = useSubjectStore()
const training = useTrainingStore()
const yard = useYardStore()

// 기록과 진행 중인 수련은 로그인한 사용자마다 따로 저장해요.
const owner = String(auth.user?.id ?? '')
journal.load(owner)
if (!training.session) training.restore(owner)

const yardElement = ref(null)
const navigation = ref(null)
const sessionBar = ref(null)
const prepareButton = ref(null)
let focusDayTimer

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
  prepareButton.value?.focus({ preventScroll: true })
}

// 두루마리를 닫으면 열기 전의 자리, 탐색의 현재 항목, 수련 조작이나 폐관 수련 버튼 순으로 초점을 돌려요.
function onPanelClosed(target) {
  if (target) {
    target.focus({ preventScroll: true })
    return
  }
  const tab = navigation.value?.currentEntry()
  if (tab?.getClientRects().length) tab.focus({ preventScroll: true })
  else if (training.sceneActive && training.session) sessionBar.value?.focusPrimary()
  else prepareButton.value?.focus({ preventScroll: true })
}

// 수련 중에는 Space로 일시정지·재개, Esc로 출관(마치기) 확인을 열어요.
function onKeydown(event) {
  if (!training.session || yard.panel.open || !training.sceneActive || event.repeat) return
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
  training.save()
}

onMounted(() => {
  if (owner) void subjects.refresh()
  if (owner) void exams.refresh()
  if (owner) void journal.refreshDailyGoals()
  focusDayTimer = window.setInterval(journal.syncFocusDay, 60_000)
  document.addEventListener('visibilitychange', journal.syncFocusDay)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', onPageHide)
  yardElement.value?.focus({ preventScroll: true })
})

onBeforeUnmount(() => {
  window.clearInterval(focusDayTimer)
  document.removeEventListener('visibilitychange', journal.syncFocusDay)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('pagehide', onPageHide)
  stopAmbience?.()
  stopAmbience = undefined
})
</script>

<template>
  <main
    ref="yardElement"
    class="yard"
    :class="{
      'focus-mode': training.sceneActive,
      'hide-incense': hideIncense,
    }"
    :aria-label="yardLabel"
    tabindex="-1"
  >
    <img class="landscape" :src="images.trainingYard" alt="" />
    <div class="scene-character" aria-hidden="true">
      <div class="character-shadow"></div>
      <img :src="images.trainee" alt="" />
    </div>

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

    <SpiritPet v-if="!training.sceneActive" />

    <header class="yard-top" :hidden="training.sceneActive">
      <CharacterStatus />
      <PlanBoard />
    </header>

    <YardNavigation ref="navigation" />

    <footer class="yard-bottom yard-dock">
      <div class="training-actions" :hidden="training.sceneActive">
        <button
          ref="prepareButton"
          class="primary enter-button"
          type="button"
          data-open="prepare"
          @click="yard.openPanel('prepare')"
        >
          <span class="diamond" aria-hidden="true"></span>
          폐관 수련
        </button>
        <button
          class="quiet-button enter-button"
          type="button"
          data-open="breathing"
          @click="yard.openPanel('breathing')"
        >
          운기 조식
        </button>
      </div>

      <SessionBar
        ref="sessionBar"
        :hidden="!training.sceneActive || !training.session"
        @visit-yard="visitYard"
      />
    </footer>
  </main>

  <ScrollPanel @closed="onPanelClosed" />
</template>
