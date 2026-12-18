<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { getSubjects } from '@/api/subjects'
import { SUBJECT_NAME_MAX } from '@/lib/inputLimits'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { FREE_TRAINING } from '@/lib/subjectLinks'
import { useSubjectStore } from '@/stores/subjects'
import SubjectRegisterDialog from './SubjectRegisterDialog.vue'

const value = defineModel({ type: String, required: true })
const props = defineProps({ required: Boolean, disabled: Boolean, allowFreeTraining: Boolean })
const subjects = useSubjectStore()
const inputId = useId()
const listId = `${inputId}-subjects`
const input = ref(null)
const list = ref(null)
const expanded = ref(false)
const query = ref('')
const results = ref([])
const loading = ref(false)
const error = ref('')
const retry = ref(0)
const activeIndex = ref(-1)
const registrationName = ref('')
const term = computed(() => query.value.trim())
const tooLong = computed(() => Array.from(term.value).length > SUBJECT_NAME_MAX)
const options = computed(() => {
  const choices = [...results.value]
  if (props.allowFreeTraining && FREE_TRAINING.includes(term.value)) {
    choices.unshift({ name: FREE_TRAINING })
  } else if (!props.required && !term.value && value.value) {
    choices.unshift({ name: '' })
  }
  return choices
})
const canRegister = computed(
  () =>
    expanded.value &&
    term.value &&
    term.value !== FREE_TRAINING &&
    !tooLong.value &&
    !loading.value &&
    !error.value &&
    !results.value.length,
)

watch(
  [expanded, term, retry],
  ([open, search], _, onCleanup) => {
    results.value = []
    error.value = ''
    activeIndex.value = -1
    loading.value = open && !tooLong.value
    if (!loading.value) return

    const request = new AbortController()
    const timer = setTimeout(
      async () => {
        try {
          const found = await getSubjects(search, request.signal)
          if (!request.signal.aborted) results.value = found
        } catch (cause) {
          if (!request.signal.aborted)
            error.value = errorMessage(cause, '과목을 불러오지 못했어요.')
        } finally {
          if (!request.signal.aborted) loading.value = false
        }
      },
      search ? 160 : 0,
    )
    onCleanup(() => {
      clearTimeout(timer)
      request.abort()
    })
  },
  { flush: 'sync' },
)

watch(
  () => props.disabled,
  (disabled) => {
    if (disabled) closePicker()
  },
)

function openPicker() {
  if (!props.disabled) expanded.value = true
}

function closePicker() {
  expanded.value = false
  query.value = ''
}

function togglePicker() {
  if (expanded.value) closePicker()
  else {
    input.value?.focus()
    openPicker()
  }
}

function onInput(event) {
  if (event.isComposing && event.type === 'input') return
  query.value = event.target.value
  openPicker()
}

function onFocusOut(event) {
  if (!event.currentTarget.contains(event.relatedTarget)) closePicker()
}

function choose(subject) {
  if (subject.id) subjects.updateCached(subject.id, subject)
  commitSelection(subject.name)
}

function commitSelection(name) {
  value.value = name
  input.value?.focus({ preventScroll: true })
  closePicker()
}

function startRegistration() {
  if (!canRegister.value) return
  registrationName.value = term.value
  closePicker()
}

function retrySearch() {
  input.value?.focus()
  retry.value += 1
}

async function afterRegistration(subject) {
  const previousSearch = registrationName.value
  registrationName.value = ''
  await nextTick()
  if (subject) commitSelection(subject.name)
  else {
    query.value = previousSearch
    input.value?.focus({ preventScroll: true })
    openPicker()
  }
}

async function onKeydown(event) {
  if (event.isComposing || props.disabled) return
  if (event.key === 'Escape' && expanded.value) {
    event.preventDefault()
    event.stopPropagation()
    closePicker()
  } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    openPicker()
    const count = options.value.length
    if (!count) return
    const step = event.key === 'ArrowDown' ? 1 : -1
    activeIndex.value =
      activeIndex.value < 0 && step < 0 ? count - 1 : (activeIndex.value + step + count) % count
    await nextTick()
    list.value?.children[activeIndex.value]?.scrollIntoView({ block: 'nearest' })
  } else if (event.key === 'Enter' && expanded.value) {
    event.preventDefault()
    const option = options.value[activeIndex.value]
    if (option) choose(option)
    else startRegistration()
  }
}
</script>

<template>
  <div class="schedule-field subject-picker" @focusout="onFocusOut">
    <label :for="inputId">과목</label>
    <div class="subject-picker-control">
      <input
        :id="inputId"
        ref="input"
        :value="expanded ? query : value"
        name="subject"
        role="combobox"
        autocomplete="off"
        aria-autocomplete="list"
        :aria-controls="expanded ? listId : undefined"
        :aria-expanded="expanded"
        :aria-activedescendant="
          expanded && activeIndex >= 0 ? `${listId}-${activeIndex}` : undefined
        "
        :maxlength="SUBJECT_NAME_MAX * 2"
        :required="required"
        :disabled="disabled"
        placeholder="과목 검색"
        @focus="openPicker"
        @click="openPicker"
        @input="onInput"
        @compositionend="onInput"
        @keydown="onKeydown"
      />
      <button
        class="subject-picker-toggle"
        type="button"
        tabindex="-1"
        :disabled="disabled"
        :aria-label="expanded ? '과목 목록 닫기' : '과목 목록 열기'"
        :aria-expanded="expanded"
        @mousedown.prevent
        @click="togglePicker"
      >
        ⌄
      </button>
    </div>
    <div v-if="expanded" class="subject-picker-popup">
      <ul :id="listId" ref="list" role="listbox" aria-label="등록한 과목" :aria-busy="loading">
        <li
          v-for="(subject, index) in options"
          :id="`${listId}-${index}`"
          :key="subject.id ?? subject.name"
          role="option"
          :aria-selected="value === subject.name"
          :class="{ 'subject-picker-active': activeIndex === index }"
          @mousedown.prevent
          @click="choose(subject)"
        >
          <span
            v-if="subject.colorKey"
            class="subject-picker-swatch"
            :style="{ backgroundColor: SUBJECT_COLORS[subject.colorKey]?.swatch }"
            aria-hidden="true"
          ></span>
          {{ subject.name || '과목 선택 안 함' }}
        </li>
      </ul>
      <p v-if="tooLong" class="hint" role="status">
        검색어는 {{ SUBJECT_NAME_MAX }}자까지 입력할 수 있어요.
      </p>
      <p v-else-if="loading" class="hint" role="status">과목을 찾는 중이에요.</p>
      <template v-else-if="error">
        <p class="hint" role="alert">{{ error }}</p>
        <button class="quiet-button" type="button" @mousedown.prevent @click="retrySearch">
          다시 찾기
        </button>
      </template>
      <p v-else-if="!options.length" class="hint" role="status">
        {{ term ? '검색 결과가 없어요.' : '등록한 과목이 없어요.' }}
      </p>
      <button
        v-if="canRegister"
        class="quiet-button subject-picker-add"
        type="button"
        @mousedown.prevent
        @click="startRegistration"
      >
        + 과목 등록
      </button>
    </div>
    <SubjectRegisterDialog
      v-if="registrationName"
      :initial-name="registrationName"
      @cancel="afterRegistration()"
      @registered="afterRegistration"
    />
  </div>
</template>

<style scoped>
.subject-picker {
  position: relative;
}
.subject-picker-control {
  position: relative;
}
.subject-picker-control input[role='combobox'] {
  width: 100%;
  padding-inline-end: 40px;
}
.subject-picker-toggle {
  position: absolute;
  inset-block: 1px;
  inset-inline-end: 1px;
  width: 38px;
  border: 0;
  background: transparent;
  color: var(--paper);
  font: inherit;
  cursor: pointer;
}
.subject-picker-popup {
  position: absolute;
  z-index: 3;
  inset-inline: 0;
  inset-block-start: calc(100% + 4px);
  padding: 6px;
  border: 1px solid var(--line);
  border-radius: 5px;
  background: #fff8ea;
  box-shadow: 0 5px 18px rgb(65 41 21 / 18%);
}
.subject-picker-popup ul {
  max-height: min(210px, 33dvh);
  overflow: auto;
  margin: 0;
  padding: 0;
  list-style: none;
}
.subject-picker-popup li {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 34px;
  padding: 6px 8px;
  border-radius: 3px;
  color: var(--paper);
  overflow-wrap: anywhere;
  cursor: pointer;
}
.subject-picker-popup li:is(:hover, .subject-picker-active) {
  background: #eee0c6;
}
.subject-picker-swatch {
  flex: 0 0 8px;
  height: 8px;
  border-radius: 50%;
}
.subject-picker-popup .hint {
  margin: 5px 8px;
}
.subject-picker-popup .subject-picker-add {
  width: 100%;
  margin-block-start: 4px;
  text-align: left;
}
</style>
