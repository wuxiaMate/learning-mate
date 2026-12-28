<script setup>
// 설정의 하루 목표와 내 계정 관리
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { errorCode, errorMessage } from '@/api/errors'
import {
  endFocusSession,
  endFocusSessionFromOtherDevice,
  getActiveFocusSession,
} from '@/api/sessions'
import { withdrawAccount } from '@/api/users'
import { PANEL_PROPS } from '@/lib/panel'
import { releaseAlarm } from '@/lib/push'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import AlarmSetting from './AlarmSetting.vue'
import MarketingConsentSetting from './MarketingConsentSetting.vue'
import NicknameChangeForm from './NicknameChangeForm.vue'
import OccupationSetting from './OccupationSetting.vue'
import TimelapseSetting from './TimelapseSetting.vue'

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
const checkingActiveEnd = ref(false)
const logoutConfirm = ref(null)
const logoutTrigger = ref(null)
const withdrawalTrigger = ref(null)
const logoutError = ref('')
const accountAction = ref('logout')
const activeEnd = ref(null)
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

/**
 * 로그아웃 확인 창 열기
 * 1. 이전 요청의 오류 초기화
 * 2. 확인 창을 열고 취소 버튼에 초점 이동
 */
async function findActiveEnd() {
  try {
    const session = await getActiveFocusSession()
    return session ? { id: session.id } : null
  } catch (cause) {
    const id = cause.response?.data?.error?.details?.sessionId
    if (errorCode(cause) === 'SESSION_ON_OTHER_DEVICE' && id) return { id, otherDevice: true }
    throw cause
  }
}

// 창을 취소하고 다시 열면 이전 조회 결과는 새 창에 반영하지 않는다.
let logoutCheck = 0
async function requestLogout() {
  const request = ++logoutCheck
  const currentDialog = () =>
    request === logoutCheck && accountAction.value === 'logout' && logoutConfirm.value?.open
  accountAction.value = 'logout'
  activeEnd.value = null
  logoutError.value = ''
  logoutConfirm.value.showModal()
  checkingActiveEnd.value = true
  try {
    const current = await findActiveEnd()
    if (currentDialog()) activeEnd.value = current
  } catch (error) {
    if (currentDialog()) {
      logoutError.value = errorMessage(error)
    }
  } finally {
    if (request === logoutCheck) checkingActiveEnd.value = false
  }
}

function requestWithdrawal() {
  accountAction.value = 'withdraw'
  activeEnd.value = null
  logoutError.value = ''
  logoutConfirm.value.showModal()
}

/**
 * 확인 창 닫기 제어
 * 1. 로그아웃 요청 중이면 Esc로 닫기 차단
 */
function onLogoutCancel(event) {
  if (signingOut.value) event.preventDefault()
}

/**
 * 확인 창 닫기 후 초점 복귀
 * 1. 설정 화면의 로그아웃 버튼에 초점 이동
 */
function focusAccountTrigger() {
  if (logoutConfirm.value?.open) return
  const trigger = accountAction.value === 'withdraw' ? withdrawalTrigger.value : logoutTrigger.value
  trigger?.focus({ preventScroll: true })
}

/**
 * 확인 버튼으로 로그아웃 실행
 * 1. 현재 세션 종료 요청 (실패 시 확인 창에 오류 표시)
 * 2. 다음 사용자에게 알림이 가지 않게 이 기기의 일정 알림 해제
 * 3. 진행 중 수련 일시정지와 화면 상태 정리
 * 4. 정문으로 이동
 */
async function logout() {
  if (signingOut.value) return
  signingOut.value = true
  logoutError.value = ''
  try {
    if (accountAction.value === 'withdraw') {
      if (await withdrawAccount()) return
      auth.user = null
    } else {
      const current = await findActiveEnd()
      if (current && current.id !== activeEnd.value?.id) {
        activeEnd.value = current
        return
      }
      if (current?.otherDevice) {
        await endFocusSessionFromOtherDevice(current.id)
      } else if (current && training.session?.sessionId === current.id) {
        const ended = await training.finishOnServer()
        if (!ended) throw new Error(training.endError)
      } else if (current) {
        await endFocusSession(current.id, new Date().toISOString())
      }
      await releaseAlarm().catch(() => {})
      await auth.signOut()
    }
  } catch (error) {
    logoutError.value = errorMessage(error)
    return
  } finally {
    signingOut.value = false
  }
  logoutConfirm.value?.close()
  yard.closePanel()
  training.suspend()
  yard.reset()
  if (accountAction.value === 'withdraw') rooms.clearWithdrawnAccount()
  else rooms.leaveAll()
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
  <section class="settings-group" aria-labelledby="settings-subject-title">
    <h3 id="settings-subject-title">과목</h3>
    <div class="settings-row">
      <span>내 과목</span>
      <button class="side-text-button" type="button" @click="yard.openPanel('taxonomy')">
        과목 관리 ›
      </button>
    </div>
  </section>
  <AlarmSetting />
  <TimelapseSetting />
  <section class="settings-group settings-account" aria-labelledby="settings-account-title">
    <h3 id="settings-account-title">내 계정</h3>
    <div class="settings-row">
      <p class="settings-identity">
        <strong>{{ nickname }}</strong> <span>화산문파</span>
      </p>
      <button
        ref="logoutTrigger"
        class="side-text-button"
        type="button"
        data-action="logout"
        :disabled="signingOut"
        @click="requestLogout"
      >
        로그아웃
      </button>
    </div>
    <NicknameChangeForm />
    <OccupationSetting />
    <MarketingConsentSetting />
    <button
      ref="withdrawalTrigger"
      class="side-text-button"
      type="button"
      @click="requestWithdrawal"
    >
      회원 탈퇴
    </button>
  </section>

  <dialog
    ref="logoutConfirm"
    class="logout-confirm"
    aria-labelledby="settings-logout-title"
    @cancel="onLogoutCancel"
    @close="focusAccountTrigger"
  >
    <h3 id="settings-logout-title">
      {{ accountAction === 'withdraw' ? '회원 탈퇴를 신청할까요?' : '로그아웃할까요?' }}
    </h3>
    <p v-if="accountAction === 'withdraw'">
      같은 소셜 계정으로 다시 인증하면 연결이 즉시 해제돼요. 진행 중인 수련은 출관 처리되고 모든
      합동 수련방의 멤버십이 종료돼요. 30일 이내 같은 계정으로 로그인하면 계정을 복구할 수 있어요.
    </p>
    <p v-else-if="activeEnd">수련 중에는 출관한 뒤 로그아웃할 수 있어요.</p>
    <p v-if="logoutError" class="hint" role="alert">{{ logoutError }}</p>
    <div class="choices dialog-actions">
      <button
        class="quiet-button"
        type="button"
        autofocus
        :disabled="signingOut"
        @click="logoutConfirm.close()"
      >
        취소
      </button>
      <button
        class="primary"
        type="button"
        :disabled="signingOut || (accountAction === 'logout' && checkingActiveEnd)"
        @click="logout"
      >
        {{
          signingOut
            ? '처리 중…'
            : accountAction === 'withdraw'
              ? '인증하고 탈퇴'
              : activeEnd
                ? '출관하고 로그아웃'
                : '로그아웃'
        }}
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.logout-confirm {
  box-sizing: border-box;
  width: min(320px, calc(100vw - 32px));
  padding: 20px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #f8eddb;
  color: var(--paper);
}

.logout-confirm::backdrop {
  background: rgb(27 20 14 / 48%);
}

.logout-confirm h3 {
  margin: 0 0 14px;
  font: 700 19px/1.4 var(--serif);
}

.logout-confirm .hint {
  margin-bottom: 12px;
}
</style>
