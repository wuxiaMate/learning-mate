# SettingsPanel.vue

진행 중 수련이 있으면 출관한 뒤 로그아웃하고, 탈퇴를 별도로 확인한다. [원본 파일](../../../frontend/src/components/panels/SettingsPanel.vue)

```vue
<!-- 수정 -->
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
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useRoomsStore } from '@/stores/rooms'

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
const signingOut = ref(false)
const logoutConfirm = ref(null)
const logoutTrigger = ref(null)
const logoutError = ref('')
const accountAction = ref('logout')
const activeEnd = ref(null)
const nickname = computed(() => auth.user?.nickname || '청연')

watch(
  () => journal.todayGoalMinutes,

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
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

async function requestLogout() {
  accountAction.value = 'logout'
  activeEnd.value = null
  logoutError.value = ''
  logoutConfirm.value.showModal()
  signingOut.value = true
  try {
    activeEnd.value = await findActiveEnd()
  } catch (error) {
    logoutError.value = errorMessage(error)
  } finally {
    signingOut.value = false
  }
}

function requestWithdrawal() {
  accountAction.value = 'withdraw'
  activeEnd.value = null
  logoutError.value = ''
  logoutConfirm.value.showModal()
}

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
  if (signingOut.value) return
  signingOut.value = true
  logoutError.value = ''
  try {
    if (accountAction.value === 'withdraw') {
      await withdrawAccount()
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

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
      </button>
    </div>
    <NicknameChangeForm />
    <MarketingConsentSetting />
    <button class="side-text-button" type="button" @click="requestWithdrawal">회원 탈퇴</button>
  </section>

  <dialog
    ref="logoutConfirm"

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
    aria-labelledby="settings-logout-title"
    @cancel="onLogoutCancel"
    @close="focusLogoutTrigger"
  >
    <h3 id="settings-logout-title">
      {{ accountAction === 'withdraw' ? '회원 탈퇴를 신청할까요?' : '로그아웃할까요?' }}
    </h3>
    <p v-if="accountAction === 'withdraw'">
      진행 중인 수련은 출관 처리돼요. 30일 이내 같은 계정으로 로그인하면 계정을 복구할 수 있어요.
    </p>
    <p v-else-if="activeEnd">수련 중에는 출관한 뒤 로그아웃할 수 있어요.</p>
    <p v-if="logoutError" class="hint" role="alert">{{ logoutError }}</p>
    <div class="choices dialog-actions">
      <button
        class="quiet-button"

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
      >
        취소
      </button>
      <button class="primary" type="button" :disabled="signingOut" @click="logout">
        {{
          signingOut
            ? '처리 중…'
            : accountAction === 'withdraw'
              ? '탈퇴 신청'
              : activeEnd
                ? '출관하고 로그아웃'
                : '로그아웃'
        }}
      </button>
    </div>
  </dialog>
</template>
```
