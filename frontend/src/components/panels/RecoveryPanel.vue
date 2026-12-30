<script setup>
// 진행 중인 수련 복구: 수련 중에 폐관 수련·운기 조식을 다시 누르거나, 새로고침 뒤 돌아왔을 때 열려요.
import { computed, onBeforeUnmount, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { endFocusSession, endFocusSessionFromOtherDevice } from '@/api/sessions'
import { formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { requestMotionAccess } from '@/lib/phoneLift'
import { rewardNote } from '@/lib/reward'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RealmPromotion from './RealmPromotion.vue'

const props = defineProps(PANEL_PROPS)
const training = useTrainingStore()
const yard = useYardStore()

const session = computed(() => training.session)
const outcome = computed(() => yard.autoEndedSession)
const outcomeReward = computed(() => {
  const reward = outcome.value?.reward
  return reward
    ? `+${reward.amount}${rewardNote({ ...reward, solarTerm: reward.event?.name })}`
    : ''
})
const cameraError = ref('')
const checkingCamera = ref(false)
const devCameraBypass = import.meta.env.DEV
const closingPrevious = ref(false)
const closeError = ref('')
let previousEndedAt
let disposed = false
let stream

onBeforeUnmount(() => {
  disposed = true
  stream?.getTracks().forEach((track) => track.stop())
})

const breathing = computed(() => session.value?.target === null)
const detail = computed(() => {
  if (!session.value) return ''
  return [session.value.subject, breathing.value ? '운기 조식' : '폐관 수련']
    .filter(Boolean)
    .join(' / ')
})
const totals = computed(() => {
  if (!session.value) return []
  return [
    ['저장된 순공', formatDuration(training.currentElapsed())],
    ...(breathing.value ? [] : [['목표', formatDuration(session.value.target)]]),
    [
      '마지막 저장',
      new Date(session.value.savedAt || Date.now()).toLocaleTimeString('ko-KR', {
        hour: '2-digit',
        minute: '2-digit',
      }),
    ],
  ]
})

async function closePreviousSession() {
  if (!props.itemKey || closingPrevious.value) return
  closingPrevious.value = true
  closeError.value = ''
  previousEndedAt ??= new Date().toISOString()
  try {
    await endFocusSession(props.itemKey, previousEndedAt)
    if (!disposed) yard.closePanel()
  } catch (cause) {
    if (!disposed) closeError.value = errorMessage(cause, '출관을 확인하지 못했어요.')
  } finally {
    closingPrevious.value = false
  }
}

async function closeOtherSession() {
  if (!props.itemKey || closingPrevious.value) return
  closingPrevious.value = true
  closeError.value = ''
  try {
    yard.autoEndedSession = await endFocusSessionFromOtherDevice(props.itemKey)
    if (!disposed) yard.openPanel('recovery-other-ended')
  } catch (cause) {
    if (!disposed) closeError.value = errorMessage(cause, '출관을 확인하지 못했어요.')
  } finally {
    closingPrevious.value = false
  }
}

async function resume(skipCamera = false) {
  if (!session.value || checkingCamera.value) return
  requestMotionAccess()
  const expected = session.value
  checkingCamera.value = true
  cameraError.value = ''
  try {
    if (skipCamera && !devCameraBypass) return
    if (!skipCamera) {
      stream = await navigator.mediaDevices?.getUserMedia({ video: true, audio: false })
    }
    if (disposed || session.value !== expected) return
    const takeCamera = () => {
      if (disposed) return
      if (stream?.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted)) {
        const camera = stream
        stream = undefined
        return camera
      }
      cameraError.value = '카메라를 확인한 뒤 다시 시도해 주세요.'
    }
    if (expected.sessionId) {
      await yard.checkTraining(undefined, {}, { id: expected.sessionId, takeCamera, skipCamera })
    } else {
      const camera = skipCamera ? undefined : takeCamera()
      if (camera || skipCamera) yard.resumeSession(camera, skipCamera)
    }
  } catch {
    if (!disposed) cameraError.value = '카메라 권한과 연결을 확인한 뒤 다시 시도해 주세요.'
  } finally {
    stream?.getTracks().forEach((track) => track.stop())
    stream = undefined
    if (!disposed) checkingCamera.value = false
  }
}
</script>

<template>
  <div v-if="props.name === 'recovery-other-device'" class="side-data">
    <p role="status">다른 기기에서 수련 중이에요.</p>
    <p v-if="closeError" class="hint" role="alert">{{ closeError }}</p>
    <button
      v-if="itemKey"
      class="primary"
      type="button"
      :disabled="closingPrevious"
      @click="closeOtherSession"
    >
      그 수련 출관하기
    </button>
  </div>
  <div v-else-if="props.name === 'recovery-awaiting-end'" class="side-data">
    <p role="status">이 브라우저에서 마친 수련이 서버에는 아직 진행 중으로 남아 있어요.</p>
    <p v-if="closeError" class="hint" role="alert">{{ closeError }}</p>
    <div class="choices dialog-actions">
      <button class="quiet-button" type="button" @click="yard.closePanel()">닫기</button>
      <button
        class="primary"
        type="button"
        :disabled="closingPrevious"
        @click="closePreviousSession"
      >
        서버 수련 마치기
      </button>
    </div>
  </div>
  <div
    v-else-if="['recovery-auto-ended', 'recovery-other-ended'].includes(props.name) && outcome"
    class="side-data"
  >
    <RealmPromotion v-if="outcome.reward?.promotion" :promotion="outcome.reward.promotion" />
    <h3>{{ outcome.title || '수련 결과' }}</h3>
    <p v-if="outcome.endReason !== 'USER'" class="side-note">
      {{ outcome.endReason === 'PAUSE_TIMEOUT' ? '일시정지 시간이 길어' : '연결이 오래 끊겨' }}
      수련이 자동으로 끝났어요.
    </p>
    <dl class="overview-totals">
      <div v-if="outcome.roundNo">
        <dt>회차</dt>
        <dd>제 {{ outcome.roundNo }}회</dd>
      </div>
      <div>
        <dt>실제 순공</dt>
        <dd>{{ formatDuration(outcome.focusSeconds * 1000) }}</dd>
      </div>
      <div v-if="outcomeReward">
        <dt>수련 내공</dt>
        <dd>{{ outcomeReward }}</dd>
      </div>
    </dl>
    <button class="quiet-button" type="button" @click="yard.closePanel()">연무장으로</button>
  </div>
  <div v-else-if="session" class="side-data">
    <h3 id="recovery-name">{{ session?.name }}</h3>
    <p id="recovery-detail" class="side-note">{{ detail }}</p>
    <dl id="recovery-totals" class="overview-totals">
      <div v-for="[label, value] in totals" :key="label">
        <dt>{{ label }}</dt>
        <dd>{{ value }}</dd>
      </div>
    </dl>
    <p v-if="session.gapExcluded" class="hint">
      2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.
    </p>
    <p v-if="cameraError || yard.recoveryError" class="hint" role="alert">
      {{ cameraError || yard.recoveryError }}
    </p>
    <div class="choices dialog-actions">
      <button
        class="side-text-button"
        type="button"
        data-open="recovery-example"
        @click="yard.openPanel('recovery-example')"
      >
        카메라 복구 예시
      </button>
      <button class="quiet-button" type="button" data-action="close" @click="yard.closePanel()">
        나중에
      </button>
      <button
        class="primary"
        type="button"
        data-action="resume-session"
        :disabled="checkingCamera || yard.trainingLookup"
        @click="resume()"
      >
        카메라 확인 후 이어하기
      </button>
      <button
        v-if="devCameraBypass"
        class="quiet-button"
        type="button"
        :disabled="checkingCamera || yard.trainingLookup"
        @click="resume(true)"
      >
        카메라 없이 이어하기
      </button>
    </div>
  </div>
</template>
