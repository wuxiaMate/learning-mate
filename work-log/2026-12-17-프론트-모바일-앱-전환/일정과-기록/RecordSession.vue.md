# 회차 상세 복귀

[원본 frontend/src/components/panels/RecordSession.vue](../../../frontend/src/components/panels/RecordSession.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

상세를 열기 직전 위치를 기억하고 구간 응답이 도착한 뒤 목록 스크롤과 초점을 복원한다.

## 핵심 코드

```vue
<!-- 수정 · 회차 상세 복귀 -->
<script setup>
// 수련록의 한 회차: 시작 시각, 이름, 분량을 한 줄에 두고, 펼치면 구간 띠와 내공을 보여요.
import { computed, watch, ref } from 'vue'
import { getRecord } from '@/api/records'
import { useApiQuery } from '@/composables/useApiQuery'
import { SERVICE_TIME_ZONE, clockFormatter, formatDuration } from '@/lib/dates'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { recordEvents, trainingRecordDetail } from '@/lib/records'
import { useJournalStore } from '@/stores/journal'
import { rewardNote } from '@/stores/training'
import { useYardStore } from '@/stores/yard'
import RecordTimeline from './RecordTimeline.vue'

const props = defineProps({
  record: { type: Object, required: true },
  index: { type: [String, Number], required: true },
  open: { type: Boolean, default: false },
  hasDeviceVideo: { type: Boolean, default: false },
  restoring: { type: Boolean, default: false },
  origin: { type: String, required: true },
})
const emit = defineEmits(['toggle'])

const journal = useJournalStore()
const yard = useYardStore()
const detailButton = ref(null)

const clock = computed(() => clockFormatter(SERVICE_TIME_ZONE).format(props.record.startedAt))
const detailQuery = useApiQuery(
  () => (props.open && typeof props.index === 'string' ? props.index : null),
  (id, signal) => (id ? getRecord(id, signal) : null),
  '수련 구간을 불러오지 못했어요.',
)
// 구간 띠가 나타나면 목록 높이가 바뀌므로 첫 조회가 끝난 뒤 위치를 복원한다.
if (props.restoring && props.open) {
  watch(
    detailQuery.loading,
    () => {
      if (!props.open || !detailButton.value) return
      const scroller = detailButton.value.closest('.panel-content')
      if (scroller && yard.recordView?.scrollTop != null)
        scroller.scrollTop = yard.recordView.scrollTop
      detailButton.value.scrollIntoView({ block: 'nearest' })
      detailButton.value.focus({ preventScroll: true })
    },
    { flush: 'post', once: true },
  )
}
const detail = computed(() =>
  detailQuery.data.value?.record.id === props.index
    ? trainingRecordDetail(detailQuery.data.value, props.record)
    : props.record,
)
const events = computed(() => recordEvents(detail.value))
const note = computed(() => rewardNote(detail.value).trim())

function openDetail() {
  const scroller = detailButton.value.closest('.panel-content')
  if (yard.recordView) yard.recordView.scrollTop = scroller?.scrollTop
  yard.openPanel('record-detail', { record: String(props.index), origin: props.origin })
}
// ... 기존 구현 생략
</script>
```
