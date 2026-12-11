# PreparePanel.vue

수련 환경 서버 기본값을 적용하고 카메라 장치 정보는 같은 브라우저에 보존한다. [원본 파일](../../../frontend/src/components/panels/PreparePanel.vue)

```vue
<!-- 수정 -->
// 카메라가 연결되어야 다음 단계로 넘어가고 수련을 시작할 수 있어요. (시안 training-setup.js)
import { computed, nextTick, onBeforeUnmount, reactive, ref, shallowRef } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { clearSessionStart, prepareSessionStart, startFocusSession } from '@/api/sessions'
import { getTrainingSetup, saveTrainingSetup } from '@/api/trainingSetup'
import SubjectField from '@/components/panels/SubjectField.vue'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { placeImages } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
const startError = ref('')
const STEPS = ['intro', 'environment', 'guide']
const configuring = computed(() => STEPS[step.value] === 'environment')
const defaultName = breathing ? '운기 조식' : '폐관 수련'
const defaultSubject = ref(previous?.subject || (previous?.subjectId === null ? FREE_TRAINING : ''))
const defaultMinutes = ref(validMinutes(previous?.minutes) ?? 50)
const sessionKind = breathing ? 'BREATHING' : 'SECLUSION'
const tracks = ['NONE', 'RAIN', 'WIND']
let setupVersion = null
const selectedDate = ref(plan.value?.date ?? scheduleDate())
const queryDate = computed(() => (configuring.value ? selectedDate.value : null))
const {
  plans,

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
  volume: initial.volume,
  skyTime: breathing && initial.skyTime === 'target' ? 'cycle' : initial.skyTime,
  incense: initial.incense,
  name: plan.value?.name ?? defaultName,
  subject: plan.value ? plan.value.subject || FREE_TRAINING : defaultSubject.value,
  exam: plan.value?.exam ?? '',
  minutes: plan.value?.minutes ?? defaultMinutes.value,
})

const availableExams = computed(() =>
  exams.items.filter(({ examDate }) => examDate >= journal.focusToday()),

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
function selectPlan(id) {
  plan.value = planOptions.value.find((option) => option.id === id)
  const selected = plan.value
  form.name = selected?.name ?? defaultName
  form.subject = selected ? selected.subject || FREE_TRAINING : defaultSubject.value
  form.exam = selected?.exam ?? ''
  form.minutes = selected?.minutes ?? defaultMinutes.value
  subjectError.value = ''
}

/* ---------- 카메라 ---------- */

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
let deviceId = previous?.deviceId || ''
let cameraRequest = 0
let active = true

async function restoreServerSetup() {
  try {
    const { setup, subjectName, version } = await getTrainingSetup(sessionKind)
    if (!active) return
    setupVersion = version
    if (!setup || step.value !== 0) return
    defaultSubject.value = setup.subjectId ? (subjectName ?? '') : FREE_TRAINING
    defaultMinutes.value = validMinutes(setup.minutes) ?? 50
    Object.assign(form, {
      place: setup.place.toLowerCase(),
      sound: SOUNDS[tracks.indexOf(setup.track)] ?? initial.sound,
      volume: setup.volume,
      skyTime: setup.skyTime.toLowerCase(),
      incense: setup.incense,
      ...(!plan.value && { subject: defaultSubject.value, minutes: defaultMinutes.value }),
    })
  } catch {
    // 서버 설정을 읽지 못하면 이 기기에 남긴 수련 환경을 표시해요.
  }
}

const serverSetupReady = auth.user?.id ? restoreServerSetup() : Promise.resolve()

async function rememberServerSetup(owner, duration, linked, selected) {
  try {
    const version = setupVersion ?? (await getTrainingSetup(sessionKind)).version
    if (auth.user?.id !== owner) return
    await saveTrainingSetup(sessionKind, {
      version,
      minutes: duration,
      subjectId: linked.subjectId,
      place: selected.place.toUpperCase(),
      track: tracks[SOUNDS.indexOf(selected.sound)],
      volume: selected.volume,
      skyTime: selected.skyTime.toUpperCase(),
      incense: selected.incense,
    })
  } catch (cause) {
    if (auth.user?.id === owner)
      yard.setupNotice = errorMessage(cause, '서버에 수련 환경을 저장하지 못했어요.')
  }
}

const connected = computed(() => {
  void cameraTick.value
  return Boolean(
    stream.value?.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted),

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
    stream.value?.getVideoTracks().some((track) => track.readyState === 'live' && !track.muted),
  )
}

function stopPreview(release = true) {
  cameraRequest += 1
  if (release) stream.value?.getTracks().forEach((track) => track.stop())
  stream.value = null
  if (preview.value) preview.value.srcObject = null
  cameraBusy.value = false
  cameraStatus.value = ''

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
    cameraTick.value += 1
    return
  }
  if (step.value < STEPS.length - 1) {
    if (step.value === 0) await serverSetupReady
    if (active) await showStep(step.value + 1)
    return
  }
  const duration = breathing ? null : validMinutes(form.minutes)
  if (!form.subject.trim() || (!breathing && duration === null)) {

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
    const name = form.name.trim() || defaultName
    const selectedPlan = plan.value
    const request = prepareSessionStart(owner, {
      title: name,
      kind: sessionKind,
      targetSeconds: duration === null ? null : duration * 60,
      placeCode: selected.place.toUpperCase(),
      ...(selectedPlan?.startsAt ? { planId: selectedPlan.id } : {}),
    })

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
      ...journal.settings.trainingSetup,
      [kind]: { minutes: duration, ...linked, deviceId, environment: selected },
    }
    journal.save()
    const activeCamera = stream.value
    stopPreview(false)
    yard.startSession(
      {
        name: session.title,
        ...linked,
        tag: selectedPlan?.tag,
        exam: form.exam,
        examName: journal.examName(
          form.exam,
          linkedExam.value?.id === form.exam ? linkedExam.value.name : undefined,
        ),
        planId: session.planId ?? selectedPlan?.id,
        target: session.targetSeconds === null ? null : session.targetSeconds * 1000,
        environment: selected,
        mode: 'camera-connected',
        sessionId: session.id,
        startedAt: Date.parse(session.startedAt),
      },
      activeCamera,
    )
    clearSessionStart(owner, request)
    void rememberServerSetup(owner, duration, linked, selected)
  } catch (cause) {
    if (active)
      startError.value = errorMessage(cause, '입관을 확인하지 못했어요. 다시 시도해 주세요.')
  } finally {
```
