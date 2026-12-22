<script setup>
// 수련 중 오른쪽 아래: 경과 시간, 폐관 수련의 목표 시간과 가는 진척선, 상태에 맞는 조작
import { computed, ref, watch } from 'vue'
import { formatElapsed } from '@/lib/dates'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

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
        <span>{{ training.cameraLost ? '판정 불가' : training.paused ? '일시정지' : '집중' }}</span>
        <span v-if="!breathing">
          {{ training.achieved ? '초과' : '남은 순공' }}
          {{ formatElapsed(Math.abs(training.elapsed - session.target)) }}
        </span>
      </div>
      <p v-if="training.cameraLost" role="status">카메라 연결이 끊겼어요.</p>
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
