<script setup>
import { onScopeDispose, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { ROOM_CATEGORY_LABELS, updateRoomSettings } from '@/api/rooms'
import { ROOM_NAME_MAX } from '@/lib/inputLimits'
import { ROOM_CAPACITY_MAX, ROOM_DESCRIPTION_MAX } from '@/stores/rooms'

const props = defineProps({ room: { type: Object, required: true } })
const emit = defineEmits(['updated'])
const form = reactive({})
const details = ref(null)
const saving = ref(false)
const error = ref('')
const controller = new AbortController()
onScopeDispose(() => controller.abort())

function reset() {
  const room = props.room
  Object.assign(form, {
    version: room.version,
    name: room.name,
    category: Object.keys(ROOM_CATEGORY_LABELS).find(
      (code) => ROOM_CATEGORY_LABELS[code] === room.category,
    ),
    goalHours: room.goalHours,
    capacity: room.capacity,
    description: room.description ?? '',
    nicknameRule: room.nicknameRule ?? '',
    passwordAction: 'KEEP',
    password: '',
  })
  error.value = ''
}

// toggle 이벤트는 다음 작업에서 실행될 수 있어 첫 입력을 덮어쓴다.
function beforeToggle() {
  if (!details.value.open) reset()
}

async function submit() {
  if (saving.value || !form.name?.trim()) return
  saving.value = true
  error.value = ''
  try {
    await updateRoomSettings(
      props.room.id,
      {
        version: form.version,
        name: form.name.trim(),
        category: form.category,
        goalMinutes: form.goalHours * 60,
        capacity: form.capacity,
        description: form.description.trim(),
        nicknameRule: form.nicknameRule.trim(),
        passwordAction: form.passwordAction,
        password: form.passwordAction === 'SET' ? form.password : null,
      },
      controller.signal,
    )
    if (controller.signal.aborted) return
    details.value.open = false
    emit('updated')
  } catch (cause) {
    if (!controller.signal.aborted)
      error.value = errorMessage(cause, '방 설정을 저장하지 못했어요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <details ref="details">
    <summary @click="beforeToggle">방 설정</summary>
    <form class="panel-form" @submit.prevent="submit">
      <label class="schedule-field">
        방 이름<input v-model="form.name" :maxlength="ROOM_NAME_MAX" required />
      </label>
      <div class="side-form-line">
        <label class="schedule-field">
          카테고리
          <select v-model="form.category" required>
            <option v-for="(label, code) in ROOM_CATEGORY_LABELS" :key="code" :value="code">
              {{ label }}
            </option>
          </select>
        </label>
        <label class="schedule-field">
          하루 목표 순공(시간)
          <input v-model.number="form.goalHours" type="number" min="1" max="16" required />
        </label>
        <label class="schedule-field">
          최대 인원<input
            v-model.number="form.capacity"
            type="number"
            min="2"
            :max="ROOM_CAPACITY_MAX"
            required
          />
        </label>
      </div>
      <label class="schedule-field">
        방 소개<textarea v-model="form.description" :maxlength="ROOM_DESCRIPTION_MAX" rows="3" />
      </label>
      <label class="schedule-field">
        닉네임 규칙<input v-model="form.nicknameRule" maxlength="60" />
      </label>
      <label class="schedule-field">
        비밀번호 설정
        <select v-model="form.passwordAction">
          <option value="KEEP">그대로 유지</option>
          <option value="SET">
            {{ room.passwordProtected ? '비밀번호 변경' : '비밀번호 설정' }}
          </option>
          <option v-if="room.passwordProtected" value="REMOVE">비밀번호 해제</option>
        </select>
      </label>
      <label v-if="form.passwordAction === 'SET'" class="schedule-field">
        새 비밀번호<input
          v-model="form.password"
          type="password"
          inputmode="numeric"
          pattern="[0-9]{4,8}"
          maxlength="8"
          required
        />
      </label>
      <p v-if="error" class="hint" role="alert">{{ error }}</p>
      <div class="schedule-actions">
        <button class="primary" type="submit" :disabled="saving">방 설정 저장</button>
      </div>
    </form>
  </details>
</template>
