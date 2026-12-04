<script setup>
// 과목 추가·수정·삭제. 이름을 바꾸면 그 과목을 쓰던 계획과 기록도 함께 바뀌어요.
import { nextTick, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { SUBJECT_COLORS, useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'

const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()

const index = props.itemKey === undefined ? '' : String(props.itemKey)
const item = index === '' ? undefined : journal.groups.subject[index]
const name = ref(item?.name ?? '')
const color = ref(item?.color || '청록')
const error = ref('')
const confirming = ref(false)
const confirmFirst = ref(null)

function apply(remove = false) {
  const result = journal.applyCatalog({ index, name: name.value, color: color.value }, remove)
  if (!result.ok) {
    error.value = result.error
    return
  }
  yard.openPanel('taxonomy')
}

async function askDelete() {
  confirming.value = true
  await nextTick()
  confirmFirst.value?.focus()
}
</script>

<template>
  <form
    id="side-catalog-editor"
    class="panel-form side-catalog-editor"
    :data-index="index"
    @submit.prevent="apply()"
  >
    <label class="schedule-field"
      >과목 이름<input v-model="name" name="name" :maxlength="SUBJECT_NAME_MAX" required
    /></label>
    <label class="schedule-field"
      >표시 색상<select v-model="color" name="color">
        <option v-for="option in SUBJECT_COLORS" :key="option">{{ option }}</option>
      </select></label
    >
    <p class="side-catalog-error hint" role="alert">{{ error }}</p>
    <div class="schedule-actions">
      <button
        class="quiet-button"
        type="button"
        data-catalog-delete
        :hidden="!item"
        @click="askDelete"
      >
        삭제
      </button>
      <button
        class="quiet-button"
        type="button"
        data-open="taxonomy"
        @click="yard.openPanel('taxonomy')"
      >
        취소
      </button>
      <button class="primary" type="submit">저장</button>
    </div>
    <div class="schedule-delete" :hidden="!confirming">
      <p>과목을 삭제할까요? 저장된 수련 기록은 남아요.</p>
      <button
        ref="confirmFirst"
        class="quiet-button"
        type="button"
        data-catalog-cancel
        @click="confirming = false"
      >
        계속 수정
      </button>
      <button class="primary" type="button" data-catalog-confirm @click="apply(true)">삭제</button>
    </div>
  </form>
</template>
