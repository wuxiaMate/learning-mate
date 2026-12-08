<script setup>
// 설정의 하루 목표, 기기 환경, 내 계정 관리
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import NicknameChangeForm from './NicknameChangeForm.vue'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const journal = useJournalStore()
const rooms = useRoomsStore()
const training = useTrainingStore()
const yard = useYardStore()
const router = useRouter()

const goal = ref(journal.todayGoalMinutes)
const device = reactive({
  away: journal.settings.away,
  autoResume: journal.settings.autoResume,
  contrast: journal.settings.contrast,
})
const status = ref('')
const signingOut = ref(false)
const fullscreen = ref(Boolean(document.fullscreenElement))
const fullscreenEnabled = Boolean(document.fullscreenEnabled)
const fullscreenLabel = computed(() => (fullscreen.value ? '끄기' : '켜기'))
const nickname = computed(() => auth.user?.nickname || '청연')

watch(
  () => journal.todayGoalMinutes,
  (minutes) => {
    goal.value = minutes
  },
)

function syncFullscreen() {
  fullscreen.value = Boolean(document.fullscreenElement)
}

onMounted(() => document.addEventListener('fullscreenchange', syncFullscreen))
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', syncFullscreen))

/**
 * 하루 순공 목표와 기기 설정 적용
 * 1. 하루 목표가 바뀌었으면 서버에 저장
 * 2. 기기 설정에 바뀐 값이 있으면 브라우저에 저장
 * 3. 저장 실패 시 실패한 항목 안내
 */
async function apply() {
  if (journal.savingDailyGoal) return

  status.value = ''
  const goalChanged = journal.dailyGoalStatus === 'ready' && goal.value !== journal.todayGoalMinutes
  if (goalChanged) {
    try {
      await journal.saveTodayGoal(Number(goal.value))
    } catch (error) {
      status.value = errorMessage(error, '하루 목표를 저장하지 못했어요. 다시 시도해 주세요.')
      return
    }
  }

  const changes = { ...device, away: Number(device.away) }
  const changed = Object.entries(changes).some(([key, value]) => journal.settings[key] !== value)
  if (changed && !journal.applySettings(changes)) {
    const saved = goalChanged ? '하루 목표를 저장했어요. ' : ''
    status.value = saved + '기기 설정을 저장하지 못했어요. 다시 시도해 주세요.'
    return
  }

  status.value = '적용했어요.'
}

function toggleFullscreen() {
  const request = document.fullscreenElement
    ? document.exitFullscreen()
    : document.documentElement.requestFullscreen()
  request.catch(() => {
    status.value = '전체 화면으로 전환할 수 없어요.'
  })
}

// 백엔드 세션을 끝내고 정문으로 나가요. 하던 수련은 일시정지해 저장해 둬요.
async function logout() {
  if (signingOut.value) return
  signingOut.value = true
  status.value = ''
  try {
    await auth.signOut()
  } catch (error) {
    status.value = errorMessage(error)
    signingOut.value = false
    return
  }
  yard.closePanel()
  training.suspend()
  yard.reset()
  rooms.leave()
  if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
  await router.replace({ name: 'login', query: { reason: 'logged-out' } })
}
</script>

<template>
  <form id="settings-form" class="panel-form" @submit.prevent="apply">
    <section class="settings-group" aria-labelledby="settings-focus-title">
      <h3 id="settings-focus-title">순공 기준</h3>
      <label class="settings-row">
        <span>하루 순공 목표</span>
        <span class="settings-number"
          ><input
            id="daily-goal"
            v-model="goal"
            type="number"
            name="goal"
            min="60"
            max="1440"
            step="1"
            required
            aria-label="하루 순공 목표 (분)"
            :disabled="journal.dailyGoalStatus !== 'ready' || journal.savingDailyGoal"
          /><span>분</span></span
        >
      </label>
      <div v-if="journal.dailyGoalStatus === 'error'" class="settings-row">
        <p class="hint" role="status">하루 목표를 불러오지 못했어요.</p>
        <button class="side-text-button" type="button" @click="journal.refreshDailyGoals()">
          다시 불러오기
        </button>
      </div>
    </section>
    <section class="settings-group" aria-labelledby="settings-away-title">
      <h3 id="settings-away-title">자리 이탈</h3>
      <label class="settings-row">
        <span>자리 이탈 기준</span>
        <span class="settings-number"
          ><input
            v-model="device.away"
            type="number"
            name="away"
            min="1"
            max="300"
            required
            aria-label="자리 이탈 기준 (초)"
          /><span>초</span></span
        >
      </label>
      <label class="settings-row"
        ><span>돌아오면 자동 재개</span
        ><input
          v-model="device.autoResume"
          class="settings-toggle"
          name="autoResume"
          type="checkbox"
          role="switch"
      /></label>
    </section>
    <section class="settings-group" aria-labelledby="settings-display-title">
      <h3 id="settings-display-title">화면</h3>
      <label class="settings-row"
        ><span>글자와 버튼을 진하게</span
        ><input
          v-model="device.contrast"
          class="settings-toggle"
          name="contrast"
          type="checkbox"
          role="switch"
      /></label>
      <div class="settings-row">
        <span>전체 화면</span>
        <button
          class="side-text-button"
          type="button"
          data-action="fullscreen"
          :disabled="!fullscreenEnabled"
          :aria-label="'전체 화면 ' + fullscreenLabel"
          @click="toggleFullscreen"
        >
          {{ fullscreenLabel }}
        </button>
      </div>
    </section>
    <div class="settings-save">
      <p id="settings-status" class="hint" role="status">{{ status }}</p>
      <button
        class="primary"
        type="submit"
        :disabled="journal.savingDailyGoal"
      >
        {{ journal.savingDailyGoal ? '적용 중…' : '적용' }}
      </button>
    </div>
  </form>
  <section class="settings-group settings-account" aria-labelledby="settings-account-title">
    <h3 id="settings-account-title">내 계정</h3>
    <div class="settings-row">
      <p class="settings-identity">
        <strong>{{ nickname }}</strong> <span>화산문파</span>
      </p>
      <button
        class="side-text-button"
        type="button"
        data-action="logout"
        :disabled="signingOut"
        @click="logout"
      >
        로그아웃
      </button>
    </div>
    <NicknameChangeForm />
  </section>
</template>
