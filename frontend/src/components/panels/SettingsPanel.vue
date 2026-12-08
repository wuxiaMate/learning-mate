<script setup>
// 설정의 하루 목표와 내 계정 관리
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import MarketingConsentSetting from './MarketingConsentSetting.vue'
import NicknameChangeForm from './NicknameChangeForm.vue'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const journal = useJournalStore()
const rooms = useRoomsStore()
const training = useTrainingStore()
const yard = useYardStore()
const router = useRouter()

const goal = ref(journal.todayGoalMinutes)
const status = ref('')
const signingOut = ref(false)
const nickname = computed(() => auth.user?.nickname || '청연')

watch(
  () => journal.todayGoalMinutes,
  (minutes) => {
    goal.value = minutes
  },
)

/**
 * 하루 순공 목표 적용
 * 1. 목표를 수정한 경우 서버에 오늘 목표 저장
 * 2. 성공 시 적용 완료 표시, 실패 시 저장 오류 안내
 */
async function apply() {
  if (journal.dailyGoalStatus !== 'ready' || journal.savingDailyGoal) return

  status.value = ''
  if (goal.value !== journal.todayGoalMinutes) {
    try {
      await journal.saveTodayGoal(Number(goal.value))
    } catch (error) {
      status.value = errorMessage(error, '하루 목표를 저장하지 못했어요. 다시 시도해 주세요.')
      return
    }
  }

  status.value = '적용했어요.'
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
    <div class="settings-save">
      <p id="settings-status" class="hint" role="status">{{ status }}</p>
      <button
        class="primary"
        type="submit"
        :disabled="journal.dailyGoalStatus !== 'ready' || journal.savingDailyGoal"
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
    <MarketingConsentSetting />
  </section>
</template>
