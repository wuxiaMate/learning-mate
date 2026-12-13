<script setup>
import { computed, ref, shallowRef, watch } from 'vue'
import { SERVICE_TIME_ZONE, zonedDateKey } from '@/lib/dates'
import { finalizeTimelapse, markTimelapseExported } from '@/lib/timelapse'

const props = defineProps({
  record: { type: Object, required: true },
})
const video = shallowRef(null)
const url = ref('')
const loading = ref(false)
const error = ref('')
const notice = ref('')
const approval = ref(0)
const filename = computed(() => props.record.name.replace(/[\\/:*?"<>|]/g, '-') + '-타임랩스.webm')

watch(video, (value, _, onCleanup) => {
  url.value = value ? URL.createObjectURL(value.blob) : ''
  const objectUrl = url.value
  if (objectUrl) onCleanup(() => URL.revokeObjectURL(objectUrl))
})

async function load(approvedCount = 0) {
  const { sessionId, startedAt } = props.record
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    const entry = await finalizeTimelapse(
      sessionId,
      zonedDateKey(startedAt, SERVICE_TIME_ZONE),
      (count) => count <= approvedCount,
    )
    if (props.record.sessionId !== sessionId) return
    approval.value = entry?.needsApproval ?? 0
    video.value = approval.value ? null : entry
  } catch {
    error.value = '타임랩스를 이 브라우저에 저장하지 못했어요.'
  } finally {
    loading.value = false
    if (props.record.sessionId !== sessionId) void load()
  }
}

function onExport() {
  notice.value = '저장을 요청했어요.'
  void markTimelapseExported(video.value.id).catch(() => {})
}

async function exportVideo() {
  error.value = ''
  notice.value = ''
  try {
    const file = new File([video.value.blob], filename.value, { type: video.value.blob.type })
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
    onExport()
  } catch (cause) {
    if (cause?.name !== 'AbortError') error.value = '저장하지 못했어요. 다시 시도해 주세요.'
  }
}

watch(
  () => props.record.sessionId,
  () => {
    video.value = null
    approval.value = 0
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
    <template v-else-if="approval">
      <p role="alert">
        저장 한도에 도달했어요. 이 영상을 보관하면 아직 기기에 따로 저장하지 않은 영상
        {{ approval }}개를 포함해 오래된 영상이 삭제돼요.
      </p>
      <button class="side-text-button" type="button" @click="load(approval)">
        오래된 영상 삭제 후 보관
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
