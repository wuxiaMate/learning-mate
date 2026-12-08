<script setup>
// 설정: 순공 기준, 자리 이탈, 화면, 내 계정을 한 화면에 두고 적용 버튼은 한 번만 보여 줘요.
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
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

const TIMEZONES = [
  { value: 'Asia/Seoul', label: '서울' },
  { value: 'Asia/Tokyo', label: '도쿄' },
  { value: 'America/Los_Angeles', label: '로스앤젤레스' },
  { value: 'UTC', label: 'UTC' },
]

const form = reactive({
  goal: journal.settings.goal,
  timezone: journal.settings.timezone,
  away: journal.settings.away,
  autoResume: journal.settings.autoResume,
  contrast: journal.settings.contrast,
})
const status = ref('')
const signingOut = ref(false)
const fullscreen = ref(Boolean(document.fullscreenElement))
const fullscreenEnabled = Boolean(document.fullscreenEnabled)
const nickname = computed(() => auth.user?.nickname || '청연')
const fullscreenLabel = computed(() => (fullscreen.value ? '끄기' : '켜기'))

function syncFullscreen() {
  fullscreen.value = Boolean(document.fullscreenElement)
}

onMounted(() => document.addEventListener('fullscreenchange', syncFullscreen))
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', syncFullscreen))

function apply() {
  const changes = {
    goal: Number(form.goal),
    timezone: form.timezone,
    away: Number(form.away),
    autoResume: form.autoResume,
    contrast: form.contrast,
  }
  status.value = journal.applySettings(changes)
    ? '적용했어요.'
    : '설정을 저장하지 못했어요. 다시 시도해 주세요.'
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
            v-model="form.goal"
            type="number"
            name="goal"
            min="1"
            max="1440"
            required
            aria-label="하루 순공 목표 (분)"
          /><span>분</span></span
        >
      </label>
      <label class="settings-row">
        <span>집계 시간대</span>
        <select v-model="form.timezone" name="timezone">
          <option v-for="zone in TIMEZONES" :key="zone.value" :value="zone.value">
            {{ zone.label }}
          </option>
        </select>
      </label>
    </section>
    <section class="settings-group" aria-labelledby="settings-away-title">
      <h3 id="settings-away-title">자리 이탈</h3>
      <label class="settings-row">
        <span>자리 이탈 기준</span>
        <span class="settings-number"
          ><input
            v-model="form.away"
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
          v-model="form.autoResume"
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
          v-model="form.contrast"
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
      <button class="primary" type="submit">적용</button>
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
