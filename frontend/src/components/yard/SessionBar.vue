<script setup>
// 수련 중 오른쪽 아래: 경과 시간, 폐관 수련의 목표 시간과 가는 진척선, 상태에 맞는 조작
import { computed, nextTick, ref, watch } from 'vue'
import { formatElapsed } from '@/lib/dates'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

const emit = defineEmits(['visit-yard'])
const training = useTrainingStore()
const yard = useYardStore()

const pauseButton = ref(null)
const visitButton = ref(null)
const leaveButton = ref(null)

const session = computed(() => training.session)
const breathing = computed(() => training.breathing)
const taskHidden = computed(() => breathing.value || session.value?.name === '폐관 수련')

// 목표를 채워 일시정지·연무장 버튼이 사라지면 초점을 출관으로 옮겨요.
watch(
  () => training.achieved,
  async (achieved) => {
    const hadFocus = [pauseButton.value, visitButton.value].includes(document.activeElement)
    await nextTick()
    if (achieved && hadFocus) leaveButton.value?.focus({ preventScroll: true })
  },
)

defineExpose({
  focusPrimary() {
    const target = training.achieved ? leaveButton.value : pauseButton.value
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
    <p id="session-task" class="session-task" :hidden="taskHidden">
      {{ taskHidden ? '' : session.name }}
    </p>
    <div class="session-time">
      <output id="elapsed" aria-live="off" aria-label="순공 시간">{{
        formatElapsed(training.elapsed)
      }}</output>
      <span class="session-goal" :hidden="breathing">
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
      :hidden="breathing"
      :max="breathing ? 1 : session.target"
      :value="breathing ? 0 : training.elapsed"
    ></progress>
    <div class="session-actions">
      <span class="session-status" role="status">{{ training.achieved ? '목표 달성' : '' }}</span>
      <button
        ref="visitButton"
        type="button"
        data-action="visit-yard"
        :hidden="breathing || training.achieved || !training.paused"
        @click="emit('visit-yard')"
      >
        연무장
      </button>
      <button
        ref="pauseButton"
        type="button"
        data-action="pause"
        :hidden="training.achieved"
        @click="training.togglePause()"
      >
        {{ training.paused ? '이어서 수련' : '일시정지' }}
      </button>
      <button ref="leaveButton" type="button" data-open="end" @click="yard.openPanel('end')">
        {{ breathing ? '마치기' : '출관' }}
      </button>
    </div>
  </section>
</template>
