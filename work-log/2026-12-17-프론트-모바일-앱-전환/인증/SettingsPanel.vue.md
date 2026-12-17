# 로그아웃 확인과 취소

[원본 frontend/src/components/panels/SettingsPanel.vue](../../../frontend/src/components/panels/SettingsPanel.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

확인 중에도 취소한 사용자가 버튼으로 돌아갈 수 있게 한다. 조회 번호가 현재 창과 일치할 때만 응답과 로딩 상태를 적용한다.

## 핵심 코드

```vue
<!-- 수정 · 로그아웃 확인과 취소 -->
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
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import MarketingConsentSetting from './MarketingConsentSetting.vue'
import NicknameChangeForm from './NicknameChangeForm.vue'
import TimelapseSetting from './TimelapseSetting.vue'
// ... 기존 구현 생략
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
// ... 기존 구현 생략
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
// ... 기존 구현 생략
function focusAccountTrigger() {
  if (logoutConfirm.value?.open) return
  const trigger = accountAction.value === 'withdraw' ? withdrawalTrigger.value : logoutTrigger.value
  trigger?.focus({ preventScroll: true })
}
// ... 기존 구현 생략
</script>
```
