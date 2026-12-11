# RecoveryPanel.vue

다른 기기에서 명시적 종료할 수 있도록 연결하고 복구 카메라를 수련 화면에 전달한다. [원본 파일](../../../frontend/src/components/panels/RecoveryPanel.vue)

```vue
<!-- 수정 -->
<script setup>
// 진행 중인 수련 복구: 수련 중에 폐관 수련·운기 조식을 다시 누르거나, 새로고침 뒤 돌아왔을 때 열려요.
import { computed, onBeforeUnmount, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { endFocusSession, endFocusSessionFromOtherDevice } from '@/api/sessions'
import { formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
      }),
    ],
  ]
})

async function closePreviousSession() {
  if (!props.itemKey || closingPrevious.value) return
  closingPrevious.value = true

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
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

// 수정
async function resume() {
  if (!session.value || checkingCamera.value) return
  const expected = session.value
  checkingCamera.value = true
  cameraError.value = ''
  try {
    stream = await navigator.mediaDevices?.getUserMedia({ video: true, audio: false })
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
      await yard.checkTraining(undefined, {}, { id: expected.sessionId, takeCamera })
    } else {
      const camera = takeCamera()
      if (camera) yard.resumeSession(camera)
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

<!-- 수정 -->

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

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
        서버 수련 마치기
      </button>
    </div>
  </div>
  <div
    v-else-if="['recovery-auto-ended', 'recovery-other-ended'].includes(props.name) && outcome"
    class="side-data"
  >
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

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
        data-action="resume-session"
        :disabled="checkingCamera || yard.trainingLookup"
        @click="resume"
      >
        카메라 확인 후 이어하기
      </button>
    </div>
  </div>
</template>
```
