<script setup>
// 주간표와 하루 일정 화면이 함께 쓰는 계획 추가·수정 대화상자
import { computed, ref } from 'vue'
import { localDate, longDayFormatter } from '@/lib/dates'
import ScheduleEditor from './ScheduleEditor.vue'

const props = defineProps({
  weekPlans: { type: Array, required: true },
  removePlan: { type: Function, required: true },
})
const emit = defineEmits(['cancel', 'saved', 'removed'])

const dialog = ref(null)
const editor = ref(null)
const title = computed(() =>
  editor.value ? longDayFormatter.format(localDate(editor.value.date)) + ' 일정' : '',
)

/**
 * 편집기 열기
 * 1. 기존 계획이면 계획 날짜, 새 계획이면 전달받은 날짜·시각으로 편집기 상태 생성
 * 2. 대화상자가 닫혀 있으면 모달로 표시
 */
function open(plan, date, time) {
  editor.value = { plan, date: plan?.date ?? date, time: time ?? '', id: Date.now() }
  if (!dialog.value?.open) dialog.value?.showModal()
}

function close() {
  editor.value = null
  if (dialog.value?.open) dialog.value.close()
}

function cancel() {
  close()
  emit('cancel')
}

/**
 * 대화상자 바깥 클릭 처리
 * 1. 대화상자 자체를 누른 경우만 확인
 * 2. 누른 위치가 대화상자 영역 밖이면 편집 취소
 */
function onClick(event) {
  if (event.target !== dialog.value) return
  const bounds = dialog.value.getBoundingClientRect()
  const outside =
    event.clientX < bounds.left ||
    event.clientX > bounds.right ||
    event.clientY < bounds.top ||
    event.clientY > bounds.bottom
  if (outside) cancel()
}

function onSaved(result) {
  close()
  emit('saved', result)
}

/**
 * 계획 삭제
 * 1. 부모가 넘긴 삭제 함수 실행
 * 2. 편집 중인 계획이 삭제됐거나 삭제한 반복에 속하면 편집기 닫고 removed 알림
 */
async function remove(target) {
  const result = await props.removePlan(target)
  if (!result) return
  const editing = editor.value?.plan
  if (result.removedIds.has(editing?.id) || result.inDeletedSeries(editing)) {
    close()
    emit('removed', result.deletingSeries)
  }
}

defineExpose({ open, close })
</script>

<template>
  <dialog
    ref="dialog"
    class="panel journal-editor schedule-editor-dialog"
    aria-labelledby="schedule-editor-title"
    @cancel.prevent="cancel"
    @click="onClick"
  >
    <div class="panel-fabric" aria-hidden="true"></div>
    <header class="panel-heading">
      <h2 id="schedule-editor-title">{{ title }}</h2>
      <button class="close-button" type="button" aria-label="계획 창 닫기" @click="cancel">
        ×
      </button>
    </header>
    <div class="panel-content">
      <ScheduleEditor
        v-if="editor"
        :key="editor.id"
        :plan="editor.plan"
        :date="editor.date"
        :time="editor.time"
        :week-plans="weekPlans"
        :remove-plan="remove"
        @cancel="cancel"
        @saved="onSaved"
      />
    </div>
  </dialog>
</template>
