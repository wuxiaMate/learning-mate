<script>
import { ref } from 'vue'

// 투명 배경 영상을 그릴 수 있는 브라우저인지. 한 번 확인한 결과를 모든 캐릭터가 함께 쓴다.
const alphaSupported = ref(null)
</script>

<script setup>
/**
 * 움직이는 캐릭터
 * - 평소에는 기본 자세(idle) 반복, play()를 부르면 동작(action)을 한 번 재생하고 기본 자세로 복귀
 * - 투명 영상을 쓸 수 없거나 자동 재생이 막힌 브라우저(Safari, 저전력 모드)에서는 움직이는 그림(WebP) 사용
 * - 영상이나 그림을 불러오는 동안에는 정지 그림 표시
 */
import { computed, nextTick, onBeforeUnmount, onMounted, watch } from 'vue'
import { filmBlocked, loadPicture, playFilm, restartPicture } from '@/lib/motion'

const props = defineProps({
  still: { type: String, required: true },
  // { film, picture } 같은 장면의 투명 영상과 움직이는 그림
  idle: { type: Object, required: true },
  action: { type: Object, default: null },
})

const PROBE_SIZE = 16

const figure = ref(null)
const idleVideo = ref(null)
const actionVideo = ref(null)
const idlePicture = ref(null)
const actionPicture = ref(null)
const idleReady = ref(false)
// 'rest' 기본 자세 | 'loading' 동작 첫 장면을 기다리는 중 | 'acting' 동작 재생 중
const phase = ref('rest')
const usePictures = computed(() => filmBlocked.value || alphaSupported.value === false)

// 불러온 그림 파일. 첫 장면부터 다시 보여 줄 때 재사용한다.
let idleFile = null
let actionFile = null
let actionTimer = null

const visible = computed(() => {
  if (phase.value === 'acting') return 'action'
  return idleReady.value ? 'idle' : 'still'
})

function onNextFrame(video, callback) {
  if ('requestVideoFrameCallback' in video) video.requestVideoFrameCallback(callback)
  else video.addEventListener('timeupdate', callback, { once: true })
}

/**
 * 투명 배경 확인
 * 1. 현재 장면을 작은 캔버스에 그려 모서리와 전체의 투명도 조회
 * 2. 아직 아무것도 그려지지 않았으면 null, 모서리가 투명하면 true, 배경이 칠해졌으면 false
 */
function probeAlpha(video) {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = PROBE_SIZE
  const context = canvas.getContext('2d')
  context.drawImage(video, 0, 0, PROBE_SIZE, PROBE_SIZE)
  const { data } = context.getImageData(0, 0, PROBE_SIZE, PROBE_SIZE)
  let painted = false
  for (let offset = 3; offset < data.length; offset += 4) painted ||= data[offset] > 128
  return painted ? data[3] < 128 : null
}

/**
 * 영상의 첫 장면이 그려지면 투명 지원 여부 전달
 * 1. 확인 전이면 현재 장면으로 판정하고 결과 저장
 * 2. 빈 장면이면 다음 장면에서 다시 확인
 */
function whenPainted(video, callback) {
  onNextFrame(video, () => {
    if (!video.isConnected) return
    alphaSupported.value ??= probeAlpha(video)
    if (alphaSupported.value === null) whenPainted(video, callback)
    else callback(alphaSupported.value)
  })
}

function hop() {
  figure.value
    ?.querySelector('.shown')
    ?.animate([{ translate: '0 0' }, { translate: '0 -6%', offset: 0.4 }, { translate: '0 0' }], {
      duration: 420,
      easing: 'ease-out',
    })
}

/**
 * 움직이는 그림으로 기본 자세 시작
 * 1. 영상으로 재생하던 동작이 있으면 정리
 * 2. 기본 자세를 불러와 정지 그림과 교체, 실패하면 정지 그림 유지
 * 3. 누르자마자 움직이도록 동작도 미리 불러옴
 */
async function startPictures() {
  phase.value = 'rest'
  idleReady.value = false
  try {
    idleFile = await loadPicture(props.idle.picture)
    if (!idlePicture.value) return
    await restartPicture(idlePicture.value, idleFile)
    idleReady.value = true
    if (props.action) actionFile ??= await loadPicture(props.action.picture)
  } catch {
    // 불러오지 못한 동작은 누를 때 다시 시도한다.
  }
}

/**
 * 움직이는 그림으로 동작 한 번 재생
 * 1. 동작을 첫 장면부터 준비해 기본 자세와 교체
 * 2. 재생 시간이 지나면 기본 자세도 첫 장면부터 준비해 다시 교체
 */
async function playPicture() {
  phase.value = 'loading'
  try {
    actionFile ??= await loadPicture(props.action.picture)
    if (!actionPicture.value) return
    await restartPicture(actionPicture.value, actionFile)
    if (!actionPicture.value) return
    phase.value = 'acting'
    actionTimer = setTimeout(finishPicture, actionFile.duration)
  } catch {
    cancelAction()
  }
}

async function finishPicture() {
  try {
    if (idleFile) await restartPicture(idlePicture.value, idleFile)
  } catch {
    // 되감지 못하면 반복 중이던 장면을 그대로 이어서 보여 준다.
  }
  phase.value = 'rest'
}

/**
 * 동작 한 번 재생
 * 1. 재생 중이거나 동작이 없으면 무시
 * 2. 영상을 쓸 수 없으면 움직이는 그림으로 재생
 * 3. 재생이 시작되면 기본 자세와 교체, 투명 지원을 확인하기 전이면 첫 장면을 확인한 뒤 교체
 * 4. 영상 재생이 막히면 바로 움직이는 그림으로 다시 재생
 */
async function play() {
  if (phase.value !== 'rest' || !props.action) return false
  if (usePictures.value) {
    await playPicture()
    return true
  }
  const video = actionVideo.value
  phase.value = 'loading'
  if (alphaSupported.value === null) {
    whenPainted(video, (supported) => (supported ? showAction() : cancelAction()))
  }
  if (await playFilm(video)) {
    if (alphaSupported.value) showAction()
  } else if (usePictures.value) {
    await nextTick()
    await playPicture()
  } else {
    cancelAction()
  }
  return true
}

function showAction() {
  if (phase.value !== 'loading') return
  phase.value = 'acting'
  // 동작이 끝나면 기본 자세를 첫 장면부터 이어 간다.
  if (idleVideo.value) {
    idleVideo.value.pause()
    idleVideo.value.currentTime = 0
  }
}

function cancelAction() {
  if (phase.value !== 'loading') return
  rest()
  hop()
}

/** 기본 자세로 돌아가고, 다음에 바로 시작하도록 동작을 첫 장면으로 되감는다. */
function rest() {
  phase.value = 'rest'
  if (idleVideo.value) void playFilm(idleVideo.value)
  if (actionVideo.value) {
    actionVideo.value.pause()
    actionVideo.value.currentTime = 0
  }
}

watch(usePictures, (use) => use && startPictures(), { flush: 'post' })

onMounted(() => {
  if (usePictures.value) {
    void startPictures()
    return
  }
  whenPainted(idleVideo.value, (supported) => {
    idleReady.value = supported
  })
  void playFilm(idleVideo.value)
})

onBeforeUnmount(() => clearTimeout(actionTimer))

defineExpose({ play })
</script>

<template>
  <span ref="figure" class="motion-figure" :data-phase="phase" aria-hidden="true">
    <img class="motion-still" :class="{ shown: visible === 'still' }" :src="still" alt="" />
    <template v-if="usePictures">
      <img ref="idlePicture" :class="{ shown: visible === 'idle' }" decoding="sync" alt="" />
      <img
        v-if="action"
        ref="actionPicture"
        class="motion-action"
        :class="{ shown: visible === 'action' }"
        decoding="sync"
        alt=""
      />
    </template>
    <template v-else>
      <video
        ref="idleVideo"
        :class="{ shown: visible === 'idle' }"
        :src="idle.film"
        autoplay
        loop
        muted
        playsinline
        disablepictureinpicture
        tabindex="-1"
      ></video>
      <video
        v-if="action"
        ref="actionVideo"
        class="motion-action"
        :class="{ shown: visible === 'action' }"
        :src="action.film"
        :preload="idleReady ? 'auto' : 'none'"
        muted
        playsinline
        disablepictureinpicture
        tabindex="-1"
        @ended="rest"
      ></video>
    </template>
  </span>
</template>

<style scoped>
.motion-figure {
  position: relative;
  display: block;
  aspect-ratio: 1;
}
/* 세 장면을 겹쳐 두고 하나만 보여 주어 교체할 때 빈 장면이 나오지 않게 한다. */
.motion-figure > * {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
  opacity: 0;
  pointer-events: none;
}
.motion-figure > .shown {
  opacity: 1;
}
</style>
