<script setup>
// 방 만들기: 방 이름·비밀번호(선택)·카테고리·하루 목표·최대 인원·소개·첫 공지·닉네임 규칙
import { onScopeDispose, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { createRoom, ROOM_CATEGORY_LABELS } from '@/api/rooms'
import { PANEL_PROPS } from '@/lib/panel'
import { ROOM_NAME_MAX } from '@/lib/inputLimits'
import {
  ROOM_CAPACITY_MAX,
  ROOM_DESCRIPTION_MAX,
  ROOM_NOTICE_MAX,
  useRoomsStore,
} from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const rooms = useRoomsStore()
const yard = useYardStore()

const formElement = ref(null)
const nameInput = ref(null)
const passwordInput = ref(null)
const form = reactive({
  name: '',
  locked: false,
  password: '',
  category: 'CERTIFICATE',
  goalHours: 4,
  capacity: 12,
  description: '',
  notice: '',
  nicknameRule: '',
})

const saving = ref(false)
const error = ref('')
let requestKey = null
const controller = new AbortController()
onScopeDispose(() => controller.abort())

/**
 * 방 만들기 제출
 * 1. 방 이름 공백 검사, 비밀번호 방이면 숫자 4~8자리 검사
 * 2. 방 생성 후 방장 입장 준비 화면으로 이동
 */
async function create() {
  if (saving.value) return
  const name = form.name.trim()
  nameInput.value.setCustomValidity(name ? '' : '방 이름을 적어 주세요.')
  passwordInput.value?.setCustomValidity(
    !form.locked || /^\d{4,8}$/.test(form.password) ? '' : '비밀번호는 숫자 4~8자리로 정해 주세요.',
  )
  if (!formElement.value.reportValidity()) return
  requestKey ??= crypto.randomUUID()
  const request = {
    requestKey,
    name,
    category: form.category,
    goalMinutes: form.goalHours * 60,
    capacity: form.capacity,
    password: form.locked ? form.password : null,
    description: form.description.trim(),
    firstNotice: form.notice.trim(),
    nicknameRule: form.nicknameRule.trim(),
  }
  saving.value = true
  error.value = ''
  try {
    const summary = await createRoom(request, controller.signal)
    if (controller.signal.aborted) return
    const room = rooms.rememberDirectoryRoom(summary, {
      owned: true,
      nicknameRule: request.nicknameRule,
    })
    yard.openPanel('together-join', { key: room.id })
  } catch (cause) {
    if (!controller.signal.aborted) error.value = errorMessage(cause, '방을 만들지 못했어요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <form
    id="room-create-form"
    ref="formElement"
    class="panel-form room-create-form"
    novalidate
    @input="requestKey = null"
    @submit.prevent.stop="create"
  >
    <div class="room-create-columns">
      <div class="room-create-column">
        <label class="schedule-field"
          >방 이름<input
            ref="nameInput"
            v-model="form.name"
            name="name"
            :maxlength="ROOM_NAME_MAX"
            placeholder="예) 정처기 실기 D-11 합숙"
            required
            @input="nameInput.setCustomValidity('')"
        /></label>
        <div class="side-form-line two">
          <label class="schedule-field"
            >카테고리
            <select v-model="form.category" name="category">
              <option v-for="(label, code) in ROOM_CATEGORY_LABELS" :key="code" :value="code">
                {{ label }}
              </option>
            </select>
          </label>
          <label class="schedule-field">
            <span
              >최대 인원 <small>(최대 {{ ROOM_CAPACITY_MAX }}명)</small></span
            >
            <input
              v-model.number="form.capacity"
              name="capacity"
              type="number"
              min="2"
              :max="ROOM_CAPACITY_MAX"
              required
            />
          </label>
        </div>
        <label class="schedule-field"
          >하루 목표 순공
          <span class="room-goal-input">
            <input
              v-model.number="form.goalHours"
              name="goalHours"
              type="number"
              min="1"
              max="16"
              required
            />
            <span>시간</span>
          </span>
        </label>
        <fieldset class="room-lock-field">
          <legend>
            <span>비밀번호 <small>(선택)</small></span>
          </legend>
          <label class="room-consent-check"
            ><input v-model="form.locked" name="locked" type="checkbox" /> 비밀번호를 아는 사람만
            들어오게 할래요</label
          >
          <input
            v-if="form.locked"
            ref="passwordInput"
            v-model="form.password"
            name="password"
            inputmode="numeric"
            maxlength="8"
            placeholder="숫자 4~8자리"
            aria-label="방 비밀번호"
            @input="passwordInput.setCustomValidity('')"
          />
        </fieldset>
      </div>
      <div class="room-create-column">
        <label class="schedule-field"
          >방 소개
          <textarea
            v-model="form.description"
            name="description"
            rows="3"
            :maxlength="ROOM_DESCRIPTION_MAX"
            placeholder="어떤 목표로 모이는 방인지 적어 주세요."
          ></textarea>
        </label>
        <label class="schedule-field">
          <span>첫 공지 <small>(선택)</small></span>
          <textarea
            v-model="form.notice"
            name="notice"
            rows="3"
            :maxlength="ROOM_NOTICE_MAX"
            placeholder="멤버에게 알릴 내용. 멤버는 공지 아래에 답변을 달 수 있어요."
          ></textarea>
        </label>
        <label class="schedule-field">
          <span>닉네임 규칙 <small>(선택)</small></span>
          <input
            v-model="form.nicknameRule"
            name="nicknameRule"
            maxlength="60"
            placeholder="예) 닉네임 뒤에 목표 과목을 붙여 주세요"
          />
        </label>
      </div>
    </div>
    <p v-if="error" class="hint" role="alert">{{ error }}</p>
    <div class="schedule-actions">
      <button
        class="quiet-button"
        type="button"
        data-open="together"
        @click="yard.openPanel('together')"
      >
        취소
      </button>
      <button class="primary" type="submit" :disabled="saving">방 만들기</button>
    </div>
  </form>
</template>
