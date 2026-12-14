<script setup>
import { computed, ref, shallowRef, watch } from 'vue'
import { SERVICE_TIME_ZONE, zonedDateKey } from '@/lib/dates'
import { discardTimelapseFrames, finalizeTimelapse } from '@/lib/timelapse'

const props = defineProps({
  record: { type: Object, required: true },
})
const video = shallowRef(null)
const url = ref('')
const loading = ref(false)
const error = ref('')
const notice = ref('')
const approval = ref([])
const filename = computed(() => props.record.name.replace(/[\\/:*?"<>|]/g, '-') + '-타임랩스.webm')

watch(video, (value, _, onCleanup) => {
  url.value = value ? URL.createObjectURL(value.blob) : ''
  const objectUrl = url.value
  if (objectUrl) onCleanup(() => URL.revokeObjectURL(objectUrl))
})

async function load(approvedIds = [], discard = false) {
  const { sessionId, startedAt } = props.record
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    if (discard) await discardTimelapseFrames(sessionId)
    const entry = await finalizeTimelapse(
      sessionId,
      zonedDateKey(startedAt, SERVICE_TIME_ZONE),
      (ids) => ids.every((id) => approvedIds.includes(id)),
    )
    if (props.record.sessionId !== sessionId) return
    approval.value = entry?.needsApproval ?? []
    video.value = approval.value.length ? null : entry
  } catch {
    error.value = '타임랩스를 이 브라우저에 저장하지 못했어요.'
  } finally {
    loading.value = false
    if (props.record.sessionId !== sessionId) void load()
  }
}

async function exportVideo() {
  const entry = video.value
  error.value = ''
  notice.value = ''
  try {
    const file = new File([entry.blob], filename.value, { type: entry.blob.type })
    const share = { files: [file] }
    const mobile = matchMedia('(pointer: coarse)').matches
    if (mobile && navigator.canShare?.(share)) {
      await navigator.share(share)
    } else {
      const download = document.createElement('a')
      download.href = url.value
      download.download = filename.value
      download.click()
    }
    if (video.value === entry) notice.value = '기기에서 파일이 저장됐는지 확인해 주세요.'
  } catch (cause) {
    if (video.value === entry && cause?.name !== 'AbortError')
      error.value = '저장하지 못했어요. 다시 시도해 주세요.'
  }
}

watch(
  () => props.record.sessionId,
  () => {
    video.value = null
    approval.value = []
    notice.value = ''
    void load()
  },
  { immediate: true },
)
</script>

<template>
  <section class="record-detail-section">
    <h4>타임랩스</h4>
    <p v-if="loading" role="status">타임랩스를 불러오고 있어요.</p>
    <template v-else-if="approval.length">
      <p role="alert">
        저장 한도에 도달했어요. 이 영상을 보관하면 오래된 영상 {{ approval.length }}개가 삭제돼요.
        계속하기 전에 필요한 영상이 기기에 따로 저장돼 있는지 확인해 주세요.
      </p>
      <button class="side-text-button" type="button" @click="load(approval)">
        오래된 영상 삭제 후 보관
      </button>
      <button class="side-text-button" type="button" @click="load([], true)">
        이번 영상 버리기
      </button>
    </template>
    <template v-else-if="url">
      <div class="record-timelapse-stage">
        <video
          :src="url"
          controls
          playsinline
          preload="metadata"
          aria-label="수련 타임랩스"
        ></video>
      </div>
      <button class="side-text-button" type="button" @click="exportVideo">기기에 저장</button>
    </template>
    <p v-else-if="!error">이 기기에 영상이 없어요.</p>
    <p v-if="notice" role="status">{{ notice }}</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <button v-if="error && !url" class="side-text-button" type="button" @click="load()">
      다시 시도
    </button>
  </section>
</template>
