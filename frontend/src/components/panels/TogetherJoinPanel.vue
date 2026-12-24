<script setup>
// 입장 준비: 비밀번호(잠긴 방), 닉네임 규칙 안내, 방 안 닉네임·상태 메시지
import { computed, onMounted, onScopeDispose, reactive, ref } from 'vue'
import { getRoomEntry, joinRoom, updateRoomSeat } from '@/api/rooms'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { validNickname } from '@/lib/inputLimits'
import { useAuthStore } from '@/stores/auth'
import { COMMON_NICKNAME_RULES, ROOM_STATUS_MAX, useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const auth = useAuthStore()
const rooms = useRoomsStore()
const yard = useYardStore()

const room = computed(() => rooms.getRoom(props.itemKey))
const seat = rooms.myProfile(room.value)
const editing = Boolean(seat)
const seatVersion = ref(seat?.version ?? 0)
const form = reactive({
  password: '',
  nickname: seat?.nickname ?? rooms.me.nickname ?? '',
  status: seat?.status ?? rooms.me.status ?? '',
})
if (!form.nickname) form.nickname = auth.user?.nickname || '청연'
const error = ref('')
const loading = ref(Boolean(room.value?.directoryOnly))
const loadError = ref('')
const saving = ref(false)
const controller = new AbortController()
onScopeDispose(() => controller.abort())

async function loadEntry() {
  loadError.value = ''
  loading.value = true
  try {
    const entry = await getRoomEntry(props.itemKey, controller.signal)
    if (controller.signal.aborted) return
    rooms.rememberEntry(entry)
    if (entry.member) {
      seatVersion.value = entry.member.version ?? seatVersion.value
      form.nickname = entry.member.nickname
      form.status = entry.member.statusMessage ?? ''
    }
  } catch (cause) {
    if (!controller.signal.aborted)
      loadError.value = errorMessage(cause, '입장 준비 정보를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  if (room.value?.directoryOnly) loadEntry()
})

const locked = computed(
  () =>
    Boolean(
      room.value?.passwordRequired ?? room.value?.passwordProtected ?? room.value?.password,
    ) &&
    !room.value.owned &&
    !editing,
)
const rules = computed(() =>
  room.value?.nicknameRule
    ? [room.value.nicknameRule, ...COMMON_NICKNAME_RULES]
    : COMMON_NICKNAME_RULES,
)

/**
 * 입장하기
 * 1. 닉네임 길이(2~12자) 검사, 실패 시 안내 문구
 * 2. 정원·비밀번호·중복 닉네임 검사 (store.joinError)
 * 3. 통과하면 내 자리 저장 후 수련방으로 이동
 */
async function enter() {
  if (!room.value || loading.value || loadError.value || saving.value) return
  const nickname = validNickname(form.nickname)
  if (!nickname) {
    error.value = '닉네임은 2~12자로 적어 주세요.'
    return
  }
  if (room.value.directoryOnly) {
    if (locked.value && !/^\d{4,8}$/.test(form.password)) {
      error.value = '비밀번호는 숫자 4~8자리로 적어 주세요.'
      return
    }
    saving.value = true
    error.value = ''
    try {
      const choice = {
        nickname,
        statusMessage: form.status.trim(),
      }
      const result = editing
        ? await updateRoomSeat(
            room.value.id,
            {
              ...choice,
              participationId: room.value.participationId,
              version: seatVersion.value,
            },
            controller.signal,
          )
        : await joinRoom(
            room.value.id,
            {
              ...choice,
              password: locked.value ? form.password : null,
            },
            controller.signal,
          )
      if (controller.signal.aborted) return
      rooms.acceptParticipation(result)
      yard.openPanel('together-room', { key: room.value.id })
    } catch (cause) {
      if (!controller.signal.aborted)
        error.value = errorMessage(
          cause,
          editing ? '내 자리를 저장하지 못했어요.' : '수련방에 들어가지 못했어요.',
        )
    } finally {
      saving.value = false
    }
    return
  }
  error.value = rooms.joinError(room.value, { password: form.password, nickname })
  if (error.value) return
  rooms.enter(room.value, { nickname, status: form.status.trim() })
  yard.openPanel('together-room', { key: room.value.id })
}

function back() {
  if (editing) yard.openPanel('together-room', { key: room.value.id })
  else yard.openPanel('together')
}
</script>

<template>
  <form v-if="room" id="room-join-form" class="room-join" novalidate @submit.prevent.stop="enter">
    <header class="room-join-summary">
      <span class="room-tag">{{ room.category }}</span>
      <strong data-room-name>{{ room.name }}</strong>
      <span
        >하루 목표 {{ room.goalHours }}시간 · {{ rooms.memberCount(room) }}/{{
          room.capacity
        }}명</span
      >
    </header>

    <p v-if="loading" class="hint" role="status">입장 준비 정보를 불러오는 중이에요.</p>
    <div v-else-if="loadError" class="hint" role="alert">
      {{ loadError }}
      <button type="button" class="quiet-button" @click="loadEntry">다시 시도</button>
    </div>
    <div v-else class="room-join-columns">
      <div class="room-join-column">
        <label v-if="locked" class="schedule-field room-password"
          >방 비밀번호
          <input
            v-model="form.password"
            name="password"
            type="password"
            inputmode="numeric"
            maxlength="8"
            placeholder="방장이 알려 준 숫자"
            data-autofocus
            @input="error = ''"
          />
        </label>
        <section class="room-rules" aria-labelledby="room-rules-title">
          <h3 id="room-rules-title">닉네임 규칙</h3>
          <ol>
            <li
              v-for="(rule, index) in rules"
              :key="rule"
              :class="{ 'room-rule-own': room.nicknameRule && index === 0 }"
            >
              {{ rule }}
            </li>
          </ol>
        </section>
      </div>
      <div class="room-join-column">
        <label class="schedule-field"
          >방 안 닉네임
          <input
            v-model="form.nickname"
            name="nickname"
            maxlength="12"
            autocomplete="off"
            :data-autofocus="locked ? null : ''"
            @input="error = ''"
          />
        </label>
        <label class="schedule-field">
          <span
            >상태 메시지 <small>({{ form.status.length }}/{{ ROOM_STATUS_MAX }})</small></span
          >
          <input
            v-model="form.status"
            name="status"
            :maxlength="ROOM_STATUS_MAX"
            placeholder="예) 오늘은 SQL 활용 끝내기"
          />
        </label>
      </div>
    </div>

    <p class="room-join-error" role="alert" :hidden="!error">{{ error }}</p>
    <div class="schedule-actions">
      <button class="quiet-button" type="button" @click="back">
        {{ editing ? '수련방으로' : '방 목록' }}
      </button>
      <button class="primary" type="submit" :disabled="loading || Boolean(loadError) || saving">
        {{ editing ? '내 자리 저장' : '입장하기' }}
      </button>
    </div>
  </form>
</template>
