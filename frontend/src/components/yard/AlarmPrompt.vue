<script setup>
// 로그인한 뒤 한 번 일정 알림을 받을지 묻고, 알림을 누르면 그날 일정을 연다.
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAlarmSetting } from '@/composables/useAlarmSetting'
import { alarmChoice, chooseAlarm, syncAlarm } from '@/lib/push'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

const PROMPT_DELAY = 1500

const route = useRoute()
const router = useRouter()
const training = useTrainingStore()
const yard = useYardStore()
const { userId, status, saving, error, change } = useAlarmSetting()
const dialog = ref(null)
let timer
let active = true

/** 1. 날짜 형식이 맞고 수련 중이 아닐 때만 수련록의 그날 일정 열기 */
function openDate(date) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || training.sceneActive) return
  dialog.value?.close()
  yard.openPanel('records', { date })
}

function onMessage(event) {
  if (event.data?.type === 'open-date') openDate(event.data.date)
}

/** 1. 아직 고르지 않은 기기이고 다른 창이나 수련이 없을 때만 질문 */
function ask() {
  if (alarmChoice(userId) || !['off', 'install'].includes(status.value)) return
  if (yard.panel.open || yard.trainingLookup || training.session) return
  dialog.value?.showModal()
}

async function accept() {
  await change(true)
  if (status.value === 'on') dialog.value?.close()
}

/** 1. 나중에를 고르거나 창을 닫으면 다시 묻지 않음 (설정에서 켤 수 있음) */
function onClose() {
  if (!alarmChoice(userId)) chooseAlarm(userId, 'off')
}

onMounted(async () => {
  navigator.serviceWorker?.addEventListener('message', onMessage)
  navigator.serviceWorker?.startMessages()
  void syncAlarm(userId, () => active)
  timer = window.setTimeout(ask, PROMPT_DELAY)
  const { date } = route.query
  if (typeof date !== 'string') return
  await router.replace({ query: {} })
  openDate(date)
})
onBeforeUnmount(() => {
  active = false
  navigator.serviceWorker?.removeEventListener('message', onMessage)
  window.clearTimeout(timer)
})
</script>

<template>
  <dialog
    ref="dialog"
    class="panel alarm-prompt"
    aria-labelledby="alarm-prompt-title"
    @close="onClose"
  >
    <h2 id="alarm-prompt-title">일정 10분 전에 알려 드릴까요?</h2>
    <p v-if="status === 'install'">
      아이폰은 사파리의 공유 버튼에서 ‘홈 화면에 추가’를 누른 뒤, 추가된 앱의 설정에서 일정 알림을
      켜 주세요.
    </p>
    <p v-else>앱을 닫아도 휴대폰으로 알려 드려요. 설정에서 언제든 끌 수 있어요.</p>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
    <div class="alarm-prompt-actions">
      <button class="quiet-button" type="button" :disabled="saving" @click="dialog.close()">
        {{ status === 'off' ? '나중에' : '확인' }}
      </button>
      <button
        v-if="status === 'off'"
        class="primary"
        type="button"
        :disabled="saving"
        @click="accept"
      >
        {{ saving ? '켜는 중…' : '알림 받기' }}
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.alarm-prompt[open] {
  gap: 12px;
}
.alarm-prompt h2 {
  margin: 0;
  font: 700 19px/1.4 var(--serif);
}
.alarm-prompt p {
  margin: 0;
}
.alarm-prompt-actions {
  display: flex;
  gap: 8px;
}
.alarm-prompt-actions button {
  flex: 1;
}
</style>
