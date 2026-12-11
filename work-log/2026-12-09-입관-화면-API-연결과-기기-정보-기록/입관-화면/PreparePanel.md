# PreparePanel.vue

[원본 파일](../../../frontend/src/components/panels/PreparePanel.vue)

## 역할과 변경 내용

카메라·과목을 확인해 입관 API를 호출하고, 서버에서 확인한 세션으로 수련 화면을 연다. 응답 전 중복 클릭과 실패 시 화면 전환을 막는다.

## 핵심 코드

```html
<!-- 수정 또는 추가 -->
<script setup>
// 폐관 수련·운기 조식 준비: 보상 안내 → 수련 환경(카메라, 장소, 배경음, 과목, 집중 시간) → 카메라 배치 안내
// 카메라가 연결되어야 다음 단계로 넘어가고 수련을 시작할 수 있어요. (시안 training-setup.js)
import { computed, nextTick, onBeforeUnmount, reactive, ref, shallowRef } from 'vue'
import { errorMessage } from '@/api/errors'
import { clearSessionStart, prepareSessionStart, startFocusSession } from '@/api/sessions'

<!-- ... 기존 구현 생략 -->

async function submit() {
  if (starting.value) return
  if (step.value > 0 && !hasLiveCamera()) {
    cameraTick.value += 1
    return
  }
  if (step.value < STEPS.length - 1) {
    showStep(step.value + 1)
    return
  }
  const duration = breathing ? null : validMinutes(form.minutes)
  if (!form.subject.trim() || (!breathing && duration === null)) {
    if (!form.subject.trim()) subjectError.value = '과목을 입력하거나 자유 수련을 선택해 주세요.'
    await showStep(1)
    formElement.value?.reportValidity()
    return
  }
  subjectError.value = ''
  startError.value = ''
  starting.value = true
  const owner = auth.user?.id
  try {
    let linked
    try {
      linked = await subjects.link(form.subject)
    } catch (cause) {
      if (active) {
        subjectError.value = errorMessage(cause, '과목을 연결하지 못했어요.')
        await showStep(1)
      }
      return
    }

    if (!active || !hasLiveCamera() || auth.user?.id !== owner) return
    const selected = {
      place: form.place,
      sound: form.sound,
      volume: Number(form.volume),
      skyTime: form.skyTime,
      incense: form.incense,
    }
    const name = plan?.name?.trim() || (breathing ? '운기 조식' : '폐관 수련')
    const request = prepareSessionStart(owner, {
      title: name,
      kind: breathing ? 'BREATHING' : 'SECLUSION',
      targetSeconds: duration === null ? null : duration * 60,
      placeCode: selected.place.toUpperCase(),
    })

    let session
    try {
      session = await startFocusSession(request)
    } catch (cause) {
      if ([400, 409].includes(cause.response?.status)) clearSessionStart(owner, request)
      throw cause
    }
    if (!active || auth.user?.id !== owner) return
    if (session.status !== 'ACTIVE') {
      clearSessionStart(owner, request)
      startError.value = '이전 수련은 이미 끝났어요. 시작을 다시 눌러 주세요.'
      return
    }
    if (!hasLiveCamera()) {
      startError.value = '카메라를 다시 연결한 뒤 시작을 다시 눌러 주세요.'
      return
    }

    journal.settings.trainingSetup = {
      ...journal.settings.trainingSetup,
      [kind]: { minutes: duration, ...linked, deviceId, environment: selected },
    }
    journal.save()
    yard.startSession({
      name: session.title,
      ...linked,
      tag: plan?.tag,
      exam: plan?.exam,
      planId: plan?.id,
      target: session.targetSeconds === null ? null : session.targetSeconds * 1000,
      environment: selected,
      sessionId: session.id,
      startedAt: Date.parse(session.startedAt),
    })
    clearSessionStart(owner, request)
    stopPreview()
  } catch (cause) {
    if (active)
      startError.value = errorMessage(cause, '입관을 확인하지 못했어요. 다시 시도해 주세요.')
  } finally {
    starting.value = false
  }
}

<!-- ... 기존 구현 생략 -->

    <p v-if="startError" class="hint" role="alert">{{ startError }}</p>
    <div class="prepare-actions">
      <button
        class="quiet-button"
        type="button"
        data-setup-back
        :hidden="step === 0"
        :disabled="starting"
        @click="showStep(step - 1)"
      >
        이전
      </button>
      <button
        class="primary prepare-start"
        type="submit"
        :disabled="starting || (step > 0 && !connected)"
      >
        {{ STEPS[step] === 'guide' ? '시작' : '다음' }}
      </button>
    </div>
```
