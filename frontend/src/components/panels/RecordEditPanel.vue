<script setup>
// 수련 기록 정리 (단독 화면). 저장하거나 취소하면 수련록으로 돌아가요.
import { PANEL_PROPS } from '@/lib/panel'
import { useYardStore } from '@/stores/yard'
import RecordEditForm from './RecordEditForm.vue'

defineProps(PANEL_PROPS)
const yard = useYardStore()

function back() {
  yard.openPanel('records', { origin: 'records' })
}
</script>

<template>
  <RecordEditForm :index="Number(record)" @cancel="back" @saved="back" />
</template>
