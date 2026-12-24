<script setup>
// 회차의 타임랩스: 얼굴 사진 없이 영상 표시만 두고, 재생을 눌렀을 때만 영상을 불러요.
import { nextTick, onBeforeUnmount, ref } from 'vue'
import { recordVideoExample } from '@/lib/assets'
import { useJournalStore } from '@/stores/journal'

const props = defineProps({
  name: { type: String, required: true },
  index: { type: Number, default: undefined },
})
const emit = defineEmits(['deleted'])
const journal = useJournalStore()

const video = ref(null)
const playButton = ref(null)
const deleteButton = ref(null)
const cancelButton = ref(null)
const playing = ref(false)
const confirming = ref(false)
const status = ref('')

function clearPlayer() {
  const element = video.value
  if (element?.hasAttribute('src')) {
    element.pause()
    element.removeAttribute('src')
    element.load()
  }
  playing.value = false
}

async function play() {
  status.value = ''
  const element = video.value
  element.src = recordVideoExample
  playing.value = true
  await nextTick()
  element
    .play()
    .then(() => {
      if (playing.value) element.focus({ preventScroll: true })
    })
    .catch((error) => {
      if (!playing.value || error.name === 'AbortError') return
      clearPlayer()
      status.value = '영상을 재생하지 못했어요.'
      nextTick(() => playButton.value?.focus())
    })
}

async function askDelete() {
  video.value?.pause()
  status.value = ''
  confirming.value = true
  await nextTick()
  cancelButton.value?.focus()
}

async function cancelDelete() {
  confirming.value = false
  await nextTick()
  deleteButton.value?.focus()
}

function confirmDelete() {
  if (journal.removeRecordVideo(props.index)) {
    clearPlayer()
    emit('deleted')
  } else {
    status.value = '영상 삭제를 저장하지 못했어요. 다시 시도해 주세요.'
  }
}

onBeforeUnmount(clearPlayer)
</script>

<template>
  <div class="record-timelapse">
    <div class="record-timelapse-stage">
      <button
        ref="playButton"
        class="quiet-button"
        type="button"
        data-record-video-play
        :hidden="playing"
        @click="play"
      >
        재생
      </button>
      <video
        ref="video"
        controls
        controlslist="nodownload"
        playsinline
        muted
        preload="none"
        :aria-label="name + ' 타임랩스 예시'"
        :hidden="!playing"
      ></video>
    </div>
    <div class="side-inline-links record-video-actions">
      <a class="side-text-button" :href="recordVideoExample" :download="name + '-타임랩스-예시.mp4'"
        >다운로드</a
      >
      <button
        ref="deleteButton"
        class="side-text-button"
        type="button"
        data-record-video-delete
        :hidden="index === undefined"
        @click="askDelete"
      >
        영상 삭제
      </button>
    </div>
    <div class="record-video-confirm" role="group" aria-label="타임랩스 삭제" :hidden="!confirming">
      <p>이 회차의 영상만 지울까요?</p>
      <button
        ref="cancelButton"
        class="quiet-button"
        type="button"
        data-record-video-cancel
        @click="cancelDelete"
      >
        취소
      </button>
      <button class="primary" type="button" data-record-video-confirm @click="confirmDelete">
        삭제
      </button>
    </div>
    <p class="hint" role="status" :hidden="!status">{{ status }}</p>
  </div>
</template>
