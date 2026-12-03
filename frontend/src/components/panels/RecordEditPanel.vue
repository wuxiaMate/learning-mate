<script setup>
// 수련 기록 정리 (단독 화면). 저장하거나 취소하면 왔던 수련록·기록 찾기로 돌아가요.
import { PANEL_PROPS } from '@/lib/panel'
import { RECORD_PANELS, useYardStore } from '@/stores/yard'
import RecordEditForm from './RecordEditForm.vue'

const props = defineProps(PANEL_PROPS)
const yard = useYardStore()
const source = RECORD_PANELS.has(props.origin) ? props.origin : 'records'

function back() {
  yard.openPanel(source, { origin: source })
}
</script>

<template>
  <RecordEditForm :index="Number(record)" @cancel="back" @saved="back" />
</template>
