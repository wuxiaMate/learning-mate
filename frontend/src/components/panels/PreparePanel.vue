<script setup>
// 폐관 수련·운기 조식 준비: 보상 안내 → 수련 환경(카메라, 장소, 배경음, 과목, 집중 시간) → 카메라 배치 안내
// 카메라가 연결되어야 다음 단계로 넘어가고 수련을 시작할 수 있어요. (시안 training-setup.js)
import { computed, nextTick, onBeforeUnmount, reactive, ref, shallowRef } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { clearSessionStart, prepareSessionStart, startFocusSession } from '@/api/sessions'
import { getTrainingSetup, saveTrainingSetup } from '@/api/trainingSetup'
import SubjectField from '@/components/panels/SubjectField.vue'
import { usePlansForDate } from '@/composables/usePlansForDate'
import { placeImages } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'
import { planTimeLabel, scheduleDate } from '@/lib/plans'
import {
  DURATION_PRESETS,
  PLACE_NAMES,
  PLACE_ORDER,
  PLACES_BY_MODE,
  SKY_TIMES,
  SOUNDS,
  resolveEnvironment,
  validMinutes,
} from '@/lib/setup'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useExamStore } from '@/stores/exams'
import { useAuthStore } from '@/stores/auth'
import { useJournalStore } from '@/stores/journal'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const auth = useAuthStore()
const journal = useJournalStore()
const subjects = useSubjectStore()
const exams = useExamStore()
const yard = useYardStore()

const kind = props.name === 'breathing' ? 'breathing' : 'prepare'
const breathing = kind === 'breathing'
const plan = shallowRef(typeof props.plan === 'object' ? props.plan : journal.getPlan(props.plan))
const previous = journal.settings.trainingSetup?.[kind]
const initial = resolveEnvironment(journal.settings, kind)
const places = PLACE_ORDER.filter((place) => PLACES_BY_MODE[kind].includes(place))

const formElement = ref(null)
const preview = ref(null)
const step = ref(0)
const starting = ref(false)
const subjectError = ref('')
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
  loading: plansLoading,
  error: plansError,
  refresh: refreshPlans,
} = usePlansForDate(queryDate)
const planOptions = computed(() => {
  const selected = plan.value
  return selected && !plans.value.some(({ id }) => id === selected.id)
    ? [selected, ...plans.value]
    : plans.value
})

const form = reactive({
  place: initial.place,
  sound: initial.sound,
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
)
const linkedExam = computed(() => {
  const selected = plan.value
  if (!selected?.exam || availableExams.value.some(({ id }) => id === selected.exam)) return null
  return { id: selected.exam, name: journal.examName(selected.exam, selected.examName) }
})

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

const media = navigator.mediaDevices
const stream = shallowRef(null)
const cameraTick = ref(0)
const cameraStatus = ref('')
const cameraBusy = ref(false)
const cameras = ref([])
const selectedCamera = ref('')
const devCameraBypass = import.meta.env.DEV
const cameraSkipped = ref(false)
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
  )
})

const cameraReady = computed(() => connected.value || cameraSkipped.value)

function skipCameraForTest() {
  if (!devCameraBypass) return
  stopPreview()
  cameraSkipped.value = true
}

function hasLiveCamera() {
  return Boolean(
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
  cameraTick.value += 1
}

function isCurrentCameraRequest(request) {
  return active && request === cameraRequest
}

async function listCameras(request, current) {
  const devices = await media.enumerateDevices().catch(() => [])
  if (!isCurrentCameraRequest(request)) return
  const found = devices.filter((device) => device.kind === 'videoinput' && device.deviceId)
  cameras.value = found.map((device, index) => ({
    id: device.deviceId,
    label: device.label || '카메라 ' + (index + 1),
  }))
  deviceId = current.getVideoTracks()[0]?.getSettings().deviceId || ''
  selectedCamera.value = found.some((device) => device.deviceId === deviceId) ? deviceId : ''
}

async function connectCamera() {
  stopPreview()
  if (!media?.getUserMedia) {
    cameraStatus.value = '이 환경에서는 카메라를 열 수 없어요.'
    return
  }
  const request = cameraRequest
  cameraBusy.value = true
  cameraStatus.value = '카메라 연결 중…'
  try {
    const video = deviceId ? { deviceId: { exact: deviceId } } : true
    const current = await media.getUserMedia({ video, audio: false })
    if (!isCurrentCameraRequest(request)) {
      current.getTracks().forEach((track) => track.stop())
      return
    }
    stream.value = current
    if (preview.value) preview.value.srcObject = current
    cameraStatus.value = ''
    for (const track of current.getVideoTracks()) {
      track.addEventListener('mute', () => (cameraTick.value += 1))
      track.addEventListener('unmute', () => (cameraTick.value += 1))
      track.addEventListener(
        'ended',
        () => {
          cameraTick.value += 1
          if (!isCurrentCameraRequest(request) || hasLiveCamera()) return
          stopPreview()
          cameraStatus.value = '카메라 연결이 끊겼어요. 다시 켜 주세요.'
        },
        { once: true },
      )
    }
    cameraTick.value += 1
    await listCameras(request, current)
  } catch (error) {
    if (!isCurrentCameraRequest(request)) return
    if (deviceId && ['NotFoundError', 'OverconstrainedError'].includes(error.name)) {
      deviceId = ''
      selectedCamera.value = ''
      cameraStatus.value = '선택한 카메라를 찾지 못했어요. 다시 켜면 기본 카메라를 연결해요.'
    } else {
      cameraStatus.value =
        error.name === 'NotAllowedError'
          ? '브라우저에서 카메라 권한을 확인해 주세요.'
          : error.name === 'NotFoundError'
            ? '연결된 카메라가 없어요.'
            : '카메라를 열 수 없어요.'
    }
  } finally {
    if (isCurrentCameraRequest(request)) cameraBusy.value = false
  }
}

function toggleCamera() {
  cameraSkipped.value = false
  if (stream.value) stopPreview()
  else connectCamera()
}

function onCameraChange() {
  deviceId = selectedCamera.value
  if (stream.value || cameraBusy.value) connectCamera()
}

/* ---------- 단계 ---------- */

async function showStep(index, focus = true) {
  if (index === 0 && step.value !== 0) stopPreview()
  step.value = index
  await nextTick()
  if (formElement.value?.parentElement) formElement.value.parentElement.scrollTop = 0
  if (focus) {
    formElement.value
      ?.querySelector(`[data-setup-step="${STEPS[index]}"] h3`)
      ?.focus({ preventScroll: true })
  }
}

async function submit() {
  if (starting.value) return
  if (step.value > 0 && !cameraSkipped.value && !hasLiveCamera()) {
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

    if (!active || auth.user?.id !== owner || (!cameraSkipped.value && !hasLiveCamera())) return
    const selected = {
      place: form.place,
      sound: form.sound,
      volume: Number(form.volume),
      skyTime: form.skyTime,
      incense: form.incense,
    }
    const name = form.name.trim() || defaultName
    const selectedPlan = plan.value
    const request = prepareSessionStart(owner, {
      title: name,
      kind: sessionKind,
      targetSeconds: duration === null ? null : duration * 60,
      placeCode: selected.place.toUpperCase(),
      subjectId: linked.subjectId,
      examId: form.exam || null,
      ...(selectedPlan?.startsAt ? { planId: selectedPlan.id } : {}),
    })

    let session
    try {
      session = await startFocusSession(request)
    } catch (cause) {
      if ([400, 404, 409].includes(cause.response?.status)) clearSessionStart(owner, request)
      if (active && errorCode(cause) === 'SESSION_ALREADY_ACTIVE' && (await yard.checkTraining()))
        return
      throw cause
    }
    if (!active || auth.user?.id !== owner) return
    if (session.status !== 'ACTIVE') {
      clearSessionStart(owner, request)
      startError.value = '이전 수련은 이미 끝났어요. 시작을 다시 눌러 주세요.'
      return
    }
    if (!cameraSkipped.value && !hasLiveCamera()) {
      startError.value = '카메라를 다시 연결한 뒤 시작을 다시 눌러 주세요.'
      return
    }

    journal.settings.trainingSetup = {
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
        mode: cameraSkipped.value ? 'dev-no-camera' : 'camera-connected',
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
    starting.value = false
  }
}

onBeforeUnmount(() => {
  active = false
  stopPreview()
})
</script>

<template>
  <form
    id="prepare-form"
    ref="formElement"
    class="panel-form prepare-form"
    @submit.prevent="submit"
  >
    <p id="selected-task" class="task-name" :hidden="!plan">{{ plan?.name ?? '' }}</p>

    <section class="prepare-step prepare-intro" data-setup-step="intro" :hidden="step !== 0">
      <h3 tabindex="-1" data-autofocus>수련 보상</h3>
      <p data-setup-seclusion :hidden="breathing">
        집중 시간을 정하고 수련해요. 정한 시간 대비 순공이 <strong>70% 미만</strong>이면 내공을
        <strong>0.5배</strong>만 받아요. 목표를 채우면 내공을 1.2배 받아요.
      </p>
      <p data-setup-breathing :hidden="!breathing">
        시간 제한 없이 자유롭게 수련하고, 실제로 공부한 만큼 내공을 얻어요.
      </p>
    </section>

    <section
      class="prepare-step prepare-environment"
      data-setup-step="environment"
      :hidden="step !== 1"
    >
      <h3 tabindex="-1">수련 환경</h3>
      <div class="prepare-environment-row">
        <label class="schedule-field">
          계획 날짜
          <input v-model="selectedDate" type="date" :disabled="!configuring || starting" />
        </label>
        <label class="schedule-field">
          연결할 계획 (선택)
          <select
            :value="plan?.id ?? ''"
            :disabled="!configuring || starting"
            @change="selectPlan($event.target.value)"
          >
            <option value="">연결 안 함</option>
            <option v-for="option in planOptions" :key="option.id" :value="option.id">
              {{ option.name }} ({{
                option.startsAt ? planTimeLabel(option.startsAt, option.endsAt) : option.time
              }})
            </option>
          </select>
        </label>
      </div>
      <p v-if="configuring && plansLoading" class="hint" role="status">계획을 불러오는 중이에요.</p>
      <div v-if="configuring && plansError">
        <p class="hint" role="alert">{{ plansError }}</p>
        <button class="quiet-button" type="button" @click="refreshPlans">계획 다시 불러오기</button>
      </div>
      <div class="prepare-environment-row">
        <label class="schedule-field">
          수련 이름
          <input
            v-model="form.name"
            type="text"
            name="title"
            maxlength="100"
            :disabled="!configuring || starting"
          />
        </label>
        <label class="schedule-field">
          준비하는 시험 (선택)
          <select v-model="form.exam" name="exam" :disabled="!configuring || starting">
            <option value="">선택 안 함</option>
            <option v-for="exam in availableExams" :key="exam.id" :value="exam.id">
              {{ exam.name }}
            </option>
            <option v-if="linkedExam" :value="linkedExam.id">{{ linkedExam.name }}</option>
          </select>
        </label>
      </div>
      <fieldset class="field prepare-camera">
        <legend>
          연결 카메라
          <span class="prepare-camera-hint" :hidden="cameraReady"
            >카메라가 연결되면 다음 단계로 갈 수 있어요.</span
          >
        </legend>
        <div class="prepare-camera-controls">
          <select
            v-model="selectedCamera"
            name="camera"
            aria-label="사용할 카메라"
            :disabled="!cameras.length"
            @change="onCameraChange"
          >
            <option value="">기본 카메라</option>
            <option v-for="camera in cameras" :key="camera.id" :value="camera.id">
              {{ camera.label }}
            </option>
          </select>
          <button
            class="quiet-button"
            type="button"
            data-setup-camera
            :disabled="cameraBusy"
            @click="toggleCamera"
          >
            {{ stream ? '카메라 끄기' : '카메라 켜기' }}
          </button>
          <button
            v-if="devCameraBypass && !cameraReady"
            class="quiet-button"
            type="button"
            @click="skipCameraForTest"
          >
            카메라 없이 테스트
          </button>
        </div>
        <video
          ref="preview"
          autoplay
          muted
          playsinline
          aria-label="카메라 미리보기"
          :hidden="!stream"
        ></video>
        <p v-if="cameraSkipped" class="hint" role="status">카메라 확인을 건너뛰었어요.</p>
        <p class="hint" role="status" :hidden="!cameraStatus">{{ cameraStatus }}</p>
      </fieldset>

      <fieldset class="field">
        <legend>수련 장소</legend>
        <div class="prepare-places">
          <label v-for="place in places" :key="place">
            <img :data-setup-place="place" :src="placeImages[place]" alt="" />
            <span
              ><input v-model="form.place" type="radio" name="place" :value="place" />
              {{ PLACE_NAMES[place] }}</span
            >
          </label>
        </div>
      </fieldset>

      <div class="prepare-environment-row">
        <label class="schedule-field"
          >배경음
          <select v-model="form.sound" name="sound">
            <option v-for="sound in SOUNDS" :key="sound">{{ sound }}</option>
          </select>
        </label>
        <label class="schedule-field"
          >볼륨 <output for="prepare-volume">{{ form.volume }}%</output>
          <input
            id="prepare-volume"
            v-model.number="form.volume"
            type="range"
            name="volume"
            min="0"
            max="100"
            :disabled="form.sound === '없음'"
          />
        </label>
      </div>
      <div class="prepare-environment-row">
        <SubjectField
          v-model="form.subject"
          required
          allow-free-training
          :disabled="!configuring || starting"
          @update:model-value="subjectError = ''"
        />
        <label class="schedule-field" :hidden="!breathing"
          >풍경 시간
          <select v-model="form.skyTime" name="skyTime" :disabled="form.place !== 'plum'">
            <option
              v-for="option in SKY_TIMES"
              :key="option.value"
              :value="option.value"
              :hidden="option.value === 'target' && breathing"
            >
              {{ option.label }}
            </option>
          </select>
        </label>
      </div>
      <p v-if="subjectError" class="hint" role="alert">{{ subjectError }}</p>
      <label class="prepare-incense" :hidden="breathing"
        >일주향 표시<input v-model="form.incense" type="checkbox" name="incense"
      /></label>
      <div class="prepare-line" :hidden="breathing">
        <label class="prepare-label" for="minutes">집중 시간</label>
        <div class="prepare-time">
          <input
            id="minutes"
            v-model="form.minutes"
            type="number"
            name="minutes"
            min="1"
            max="180"
            required
            :disabled="breathing || !configuring"
            aria-label="집중 시간 (분)"
          />
          <span>분</span>
        </div>
        <div class="prepare-presets" role="group" aria-label="빠른 시간 선택">
          <button
            v-for="preset in DURATION_PRESETS"
            :key="preset"
            type="button"
            :data-duration="preset"
            :aria-pressed="String(String(preset) === String(form.minutes))"
            @click="form.minutes = preset"
          >
            {{ preset }}분
          </button>
        </div>
      </div>
      <p v-if="!breathing && Number(form.minutes) > 180" class="hint">
        한 번에 최대 180분까지 수련할 수 있어요. 집중 시간을 조정해 주세요.
      </p>
    </section>

    <section class="prepare-step prepare-guide" data-setup-step="guide" :hidden="step !== 2">
      <h3 tabindex="-1">카메라 배치 방법</h3>
      <div class="prepare-guide-grid">
        <figure>
          <div class="prepare-guide-image" aria-hidden="true"></div>
          <figcaption>휴대폰을 책상 앞쪽 대각선에 놓고 몸 쪽으로 돌려 주세요.</figcaption>
        </figure>
        <figure>
          <div class="prepare-guide-image" aria-hidden="true"></div>
          <figcaption>카메라 화면에 얼굴과 상반신이 함께 보이게 해 주세요.</figcaption>
        </figure>
        <figure>
          <div class="prepare-guide-image" aria-hidden="true"></div>
          <figcaption>팔을 뻗으면 닿을 정도에 두고 화면에 맞춰 거리를 조절해 주세요.</figcaption>
        </figure>
        <figure>
          <div class="prepare-guide-image" aria-hidden="true"></div>
          <figcaption>빛이 얼굴 쪽을 비추도록 하고, 휴대폰은 거치대에 고정해 주세요.</figcaption>
        </figure>
      </div>
      <p id="prepare-camera-required" class="hint" role="status" :hidden="cameraReady">
        시작하려면 이전 단계에서 카메라를 연결해 주세요.
      </p>
    </section>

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
        :disabled="starting || (step > 0 && !cameraReady)"
      >
        {{ STEPS[step] === 'guide' ? '시작' : '다음' }}
      </button>
    </div>
  </form>
</template>
