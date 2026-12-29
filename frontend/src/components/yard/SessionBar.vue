<script setup>
// 수련 중 오른쪽 아래: 경과 시간, 폐관 수련의 목표 시간과 가는 진척선, 상태에 맞는 조작
import { computed, ref, watch } from 'vue'
import { formatElapsed } from '@/lib/dates'
import { PAUSE_REASONS, UNKNOWN_REASONS } from '@/lib/records'
import { rewardReasons } from '@/lib/reward'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import CameraSetup from './CameraSetup.vue'

const emit = defineEmits(['visit-yard'])
const rooms = useRoomsStore()
const training = useTrainingStore()
const yard = useYardStore()

const pauseButton = ref(null)
const visitButton = ref(null)
const focusToggle = ref(null)
const reconnectError = ref('')
const reconnecting = ref(false)
const previewOpen = ref(false)

const session = computed(() => training.session)
const breathing = computed(() => training.breathing)
const taskHidden = computed(() => breathing.value || session.value?.name === '폐관 수련')
const previewStream = computed(() =>
  training.sceneActive && !training.cameraLost ? training.cameraStream : null,
)

// AI가 멈춘 이유와, 다시 이어지는 조건
const HOLD_REASONS = { ...PAUSE_REASONS, AWAY: '자리 이탈' }
const HOLD_MESSAGES = {
  AWAY: '자리를 비운 시간을 빼고 멈췄어요. 돌아오면 이어져요.',
  LOW_LIGHT: '화면이 어두워 시간을 멈췄어요. 밝아지면 이어져요.',
  OCCLUDED: '카메라가 가려져 시간을 멈췄어요. 치우면 이어져요.',
  OTHER: '카메라 화면을 읽지 못해 시간을 멈췄어요. 다시 보이면 이어져요.',
  PHONE_USE: '거치 각도에서 벗어나 시간을 멈췄어요. 원래대로 두면 이어져요.',
  HEAD_DOWN: '엎드려 있어 시간을 멈췄어요. 일어나면 이어져요.',
  EYES_CLOSED: '눈을 감고 있어 시간을 멈췄어요. 눈을 뜨면 이어져요.',
  FACE_HIDDEN: '얼굴이 보이지 않아 시간을 멈췄어요. 얼굴이 보이면 이어져요.',
}
// 곧 멈출 상태를 인지했을 때의 안내. 엎드림과 얼굴 안 보임은 인지하는 즉시 멈춰서 제외
const NOTICE_SUBJECTS = {
  AWAY: '자리 비움이',
  PHONE_USE: '거치 각도에서 벗어난 상태가',
  EYES_CLOSED: '눈 감음이',
}

// 판정을 받지 못하는 동안의 안내. 수련과 시간 기록은 계속
const PENDING_MESSAGES = {
  waiting: '이용자가 많아 AI 판정 차례를 기다리고 있어요. 시간은 계속 재고 있어요.',
  failed: 'AI 판정에 연결하지 못했어요. 시간은 계속 재고 있어요.',
  replaced: '다른 화면에서 카메라를 쓰고 있어 AI 판정을 멈췄어요. 시간은 계속 재고 있어요.',
}

const stateLabel = computed(() => {
  if (training.cameraLost) return '판정 불가'
  if (training.hold in UNKNOWN_REASONS) return '판정 불가 · ' + UNKNOWN_REASONS[training.hold]
  if (training.hold) return '일시정지 · ' + HOLD_REASONS[training.hold]
  return training.paused ? '일시정지' : '집중'
})

const expected = computed(() => training.expectedReward)
const expectedReasons = computed(() => rewardReasons(expected.value ?? {}).join(' · '))

// 거치 각도는 카메라 판정보다 먼저 안내
const notice = computed(() => training.lift?.notice ?? training.cameraAi.notice)

// 카메라 AI 안내. 멈춘 수련을 직접 이은 뒤에도 같은 판정이 계속되면 알려 줘요.
const aiMessage = computed(() => {
  const { status, attention } = training.cameraAi
  if (training.cameraLost) return ''
  if (training.hold === 'PHONE_USE') return HOLD_MESSAGES.PHONE_USE
  if (training.hold) {
    if (status in PENDING_MESSAGES) return 'AI 판정 연결이 끊겼어요. 이어서 수련을 눌러 주세요.'
    return HOLD_MESSAGES[training.hold]
  }
  if (training.paused) return ''
  if (notice.value?.reason in NOTICE_SUBJECTS) {
    return `${NOTICE_SUBJECTS[notice.value.reason]} 인지되었어요. ${notice.value.seconds}초 지속되면 타이머가 멈춰요.`
  }
  if (status in PENDING_MESSAGES) return PENDING_MESSAGES[status]
  if (status === 'checking') return 'AI가 자리를 확인하고 있어요.'
  if (attention === 'HEAD_DOWN') return '엎드려 있는 것 같아요.'
  if (attention === 'EYES_CLOSED') return '눈을 감고 있는 것 같아요.'
  if (attention === 'FACE_HIDDEN') return '얼굴이 보이지 않아요.'
  return ''
})

// 멈추기까지 남은 초. 매초 바뀌므로 화면 낭독기에는 위 안내만 읽어 줘요.
const noticeSeconds = computed(() => {
  if (training.paused || training.cameraLost || !(notice.value?.reason in NOTICE_SUBJECTS))
    return null
  return Math.max(1, Math.ceil(notice.value.remaining))
})

// 연결이 끊기거나 수련을 떠나면 미리보기를 접고, 다시 열 때까지 영상을 표시하지 않아요.
watch(previewStream, () => {
  previewOpen.value = false
})

// 수련 화면 위에 방을 띄운다. 일시정지하지 않으므로 타이머는 계속 진행된다.
function openRoom() {
  const { currentRoom } = rooms
  if (currentRoom) yard.openPanel('together-room', { key: currentRoom })
  else yard.openPanel('together')
}

async function reconnect() {
  reconnecting.value = true
  reconnectError.value = ''
  try {
    await training.reconnectCamera()
  } catch {
    reconnectError.value = '카메라 연결을 확인한 뒤 다시 시도해 주세요.'
  } finally {
    reconnecting.value = false
  }
}

defineExpose({
  focusPrimary() {
    const target = training.focusView ? focusToggle.value : pauseButton.value
    target?.focus({ preventScroll: true })
  },
})
</script>

<template>
  <section
    v-if="session"
    class="session-bar"
    :aria-label="breathing ? '진행 중인 운기 조식' : '진행 중인 폐관 수련'"
  >
    <!-- 미리보기를 닫으면 video 연결만 해제하고 수련 카메라는 그대로 사용해요. -->
    <video
      v-show="previewOpen && previewStream"
      id="session-camera-preview"
      class="session-camera-preview"
      :srcObject="previewOpen ? previewStream : null"
      aria-label="내 카메라 미리보기"
      autoplay
      muted
      playsinline
    />
    <p id="session-task" class="session-task" :hidden="taskHidden || training.focusView">
      {{ taskHidden ? '' : session.name }}
    </p>
    <div class="session-time">
      <output id="elapsed" aria-live="off" aria-label="순공 시간">{{
        formatElapsed(training.elapsed)
      }}</output>
      <span class="session-goal" :hidden="breathing || training.focusView">
        <span aria-hidden="true">/</span>
        <output id="session-target" aria-live="off" aria-label="목표 시간">{{
          breathing ? '' : formatElapsed(session.target)
        }}</output>
      </span>
    </div>
    <progress
      id="session-progress"
      class="session-progress"
      aria-label="집중 목표 진척도"
      :hidden="breathing || training.focusView"
      :max="breathing ? 1 : session.target"
      :value="breathing ? 0 : training.elapsed"
    ></progress>
    <div class="session-actions">
      <div v-if="!training.focusView">
        <span class="session-status" role="status">{{ training.achieved ? '목표 달성' : '' }}</span>
        <span>{{ stateLabel }}</span>
        <span v-if="training.cameraAi.status === 'on' && !training.paused">AI 판정 중</span>
        <span v-if="!breathing">
          {{ training.achieved ? '초과' : '남은 순공' }}
          {{ formatElapsed(Math.abs(training.elapsed - session.target)) }}
        </span>
        <span v-if="expected" class="session-reward" :title="expectedReasons || null">
          예상 내공 +{{ expected.reward }}
          <small v-if="expectedReasons">{{ expectedReasons }}</small>
        </span>
      </div>
      <p v-if="training.cameraLost" role="status">카메라 연결이 끊겼어요.</p>
      <p v-if="aiMessage" role="status">{{ aiMessage }}</p>
      <p v-if="noticeSeconds" aria-hidden="true">남은 시간 {{ noticeSeconds }}초</p>
      <p v-if="training.timelapseMessage && !training.focusView" role="status">
        {{ training.timelapseMessage }}
      </p>
      <button v-if="training.cameraLost" type="button" :disabled="reconnecting" @click="reconnect">
        카메라 다시 연결
      </button>
      <p v-if="reconnectError" role="alert">{{ reconnectError }}</p>
      <button
        v-if="previewStream"
        type="button"
        :aria-expanded="previewOpen"
        aria-controls="session-camera-preview"
        @click="previewOpen = !previewOpen"
      >
        {{ previewOpen ? '내 카메라 닫기' : '내 카메라' }}
      </button>
      <button
        v-if="training.lift && (!training.paused || training.hold)"
        type="button"
        data-action="adjust-phone"
        :hidden="training.focusView && training.hold !== 'PHONE_USE'"
        @click="training.openCameraSetup()"
      >
        거치 각도 수정
      </button>
      <button ref="focusToggle" type="button" @click="training.focusView = !training.focusView">
        {{ training.focusView ? '몰입 보기 닫기' : '몰입 보기' }}
      </button>
      <button type="button" data-action="open-room" :hidden="training.focusView" @click="openRoom">
        수련방
      </button>
      <button
        ref="visitButton"
        type="button"
        data-action="visit-yard"
        :hidden="breathing || !training.paused || training.focusView"
        @click="emit('visit-yard')"
      >
        연무장
      </button>
      <button
        ref="pauseButton"
        type="button"
        data-action="pause"
        :hidden="training.focusView || training.cameraLost"
        @click="training.togglePause()"
      >
        {{ training.paused ? '이어서 수련' : '일시정지' }}
      </button>
      <button
        type="button"
        :hidden="training.focusView"
        data-open="end"
        @click="yard.openPanel('end')"
      >
        {{ breathing ? '마치기' : '출관' }}
      </button>
    </div>
    <CameraSetup
      v-if="training.settingCamera"
      :stream="training.cameraStream"
      cancellable
      @done="training.closeCameraSetup"
      @cancel="training.closeCameraSetup()"
    />
  </section>
</template>

<style scoped>
/* 영상 전체가 보이도록 여백을 허용하고 작은 화면에서도 조작 버튼 자리를 남겨요. */
.session-camera-preview {
  display: block;
  justify-self: center;
  inline-size: min(100%, 250px);
  aspect-ratio: 4 / 3;
  max-block-size: 36svh;
  border: 1px solid var(--session-accent);
  border-radius: 8px;
  background: #122129;
  object-fit: contain;
}

.session-actions {
  flex-wrap: wrap;
}
</style>
