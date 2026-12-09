<script setup>
import { nextTick, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { createSubject, deleteSubject, updateSubject } from '@/api/subjects'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'
import { PANEL_PROPS } from '@/lib/panel'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useAuthStore } from '@/stores/auth'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

const props = defineProps({
  ...PANEL_PROPS,
  subject: { type: Object, default: null },
})
const auth = useAuthStore()
const subjects = useSubjectStore()
const yard = useYardStore()
const owner = auth.user?.id
const panelKey = yard.panel.key
const item = props.subject
const name = ref(item?.name ?? '')
const color = ref(item?.colorKey ?? 'PINE')
const position = ref(subjects.items.findIndex((subject) => subject.id === item?.id) + 1)
const error = ref('')
const confirming = ref(false)
const confirmFirst = ref(null)
const deleteButton = ref(null)
const saving = ref(false)

/**
 * 과목 편집 결과 저장
 * 1. 요청한 이름·색상·위치 또는 삭제를 서버에 반영
 * 2. 같은 사용자의 과목 연결을 갱신하고 목록으로 이동
 * 3. 실패 시 편집 창에서 오류 표시
 */
async function apply(remove = false) {
  if (saving.value) return
  saving.value = true
  error.value = ''
  try {
    let subject
    if (remove) {
      await deleteSubject(item.id)
    } else {
      const draft = { name: name.value.trim(), colorKey: color.value }
      if (
        !draft.name ||
        Array.from(draft.name).length > SUBJECT_NAME_MAX ||
        draft.name === FREE_TRAINING
      ) {
        error.value = '과목 이름을 확인해 주세요. 1~40자로 입력할 수 있어요.'
        return
      }
      subject = item
        ? await updateSubject(item.id, { ...draft, position: Number(position.value) })
        : await createSubject(draft)
    }
    if (auth.user?.id !== owner) return
    subjects.updateCached(subject?.id ?? item.id, subject)
    if (yard.panel.open && yard.panel.key === panelKey) yard.openPanel('taxonomy')
  } catch (cause) {
    error.value = errorMessage(cause, '과목 변경을 저장하지 못했어요.')
  } finally {
    saving.value = false
  }
}

async function askDelete() {
  confirming.value = true
  await nextTick()
  confirmFirst.value?.focus()
}

async function cancelDelete() {
  confirming.value = false
  await nextTick()
  deleteButton.value?.focus()
}
</script>

<template>
  <form
    id="side-catalog-editor"
    class="panel-form side-catalog-editor"
    :aria-busy="saving"
    @submit.prevent="apply()"
  >
    <label class="schedule-field"
      >과목 이름<input
        v-model="name"
        name="name"
        :maxlength="SUBJECT_NAME_MAX * 2"
        :disabled="saving"
        required
    /></label>
    <label class="schedule-field"
      >표시 색상<select v-model="color" name="color" :disabled="saving">
        <option v-for="(option, key) in SUBJECT_COLORS" :key="key" :value="key">
          {{ option.label }}
        </option>
      </select></label
    >
    <label v-if="item" class="schedule-field">
      목록 순서
      <input
        v-model="position"
        name="position"
        type="number"
        min="1"
        :max="subjects.items.length"
        :disabled="saving"
        required
      />
    </label>
    <p class="side-catalog-error hint" role="alert">{{ error }}</p>
    <div class="schedule-actions">
      <button
        ref="deleteButton"
        class="quiet-button"
        type="button"
        data-catalog-delete
        :hidden="!item || confirming"
        :disabled="saving"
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
      <button class="primary" type="submit" :disabled="saving || confirming">저장</button>
    </div>
    <div class="schedule-delete" :hidden="!confirming">
      <p>이 과목이 모든 기록과 통계에서 사라져요</p>
      <button
        ref="confirmFirst"
        class="quiet-button"
        type="button"
        data-catalog-cancel
        :disabled="saving"
        @click="cancelDelete"
      >
        계속 수정
      </button>
      <button
        class="primary"
        type="button"
        data-catalog-confirm
        :disabled="saving"
        @click="apply(true)"
      >
        삭제
      </button>
    </div>
  </form>
</template>
