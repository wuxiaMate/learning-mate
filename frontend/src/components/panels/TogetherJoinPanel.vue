<script setup>
// 입장 준비: 비밀번호(잠긴 방), 닉네임 규칙 안내, 방 안 닉네임·상태 메시지, 자리 모습(카메라·영물) 선택
import { computed, onMounted, onScopeDispose, reactive, ref } from 'vue'
import { getRoomEntry, joinRoom, updateRoomSeat } from '@/api/rooms'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { validNickname } from '@/lib/inputLimits'
import { useAuthStore } from '@/stores/auth'
import { COMMON_NICKNAME_RULES, PET_LOOKS, ROOM_STATUS_MAX, useRoomsStore } from '@/stores/rooms'
import { useYardStore } from '@/stores/yard'
import RoomSeatAvatar from './RoomSeatAvatar.vue'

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
  display: seat?.cameraAgreed ? seat.display : 'pet',
  look: seat?.look ?? rooms.me.look ?? 'white',
  cameraAgreed: seat?.cameraAgreed === true,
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
      form.look = entry.member.petLook?.toLowerCase() ?? 'white'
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
const ready = computed(() => form.display === 'pet' || form.cameraAgreed)

/**
 * 입장하기
 * 1. 닉네임 길이(2~12자) 검사, 실패 시 안내 문구
 * 2. 정원·비밀번호·중복 닉네임 검사 (store.joinError)
 * 3. 통과하면 내 자리 저장 후 수련방으로 이동
 */
async function enter() {
  if (!room.value || !ready.value || loading.value || loadError.value || saving.value) return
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
        displayMode: form.display.toUpperCase(),
        petLook: form.look.toUpperCase(),
        videoAgreed: form.display === 'camera' && form.cameraAgreed,
      }
      if (editing && !choice.videoAgreed) rooms.stopSharing()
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
  rooms.enter(room.value, {
    nickname,
    status: form.status.trim(),
    display: form.display,
    look: form.look,
    cameraAgreed: form.display === 'camera' && form.cameraAgreed,
  })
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

      <fieldset class="room-join-column room-display">
        <legend>내 자리에 보일 모습</legend>
        <label class="room-display-option" :class="{ selected: form.display === 'camera' }">
          <input v-model="form.display" type="radio" name="display" value="camera" />
          <RoomSeatAvatar display="camera" />
          <span><strong>카메라 영상</strong><small>책상과 손만 보이게 두면 충분해요</small></span>
        </label>
        <label class="room-display-option" :class="{ selected: form.display === 'pet' }">
          <input v-model="form.display" type="radio" name="display" value="pet" />
          <RoomSeatAvatar display="pet" :look="form.look" />
          <span
            ><strong>영물로 대신</strong><small>카메라 없이 내 영물이 자리를 지켜요</small></span
          >
        </label>
        <div v-if="form.display === 'pet'" class="room-looks" role="group" aria-label="영물 모습">
          <button
            v-for="item in PET_LOOKS"
            :key="item.id"
            type="button"
            :aria-pressed="form.look === item.id"
            :data-look="item.id"
            @click="form.look = item.id"
          >
            {{ item.name }}
          </button>
        </div>
        <template v-else>
          <label class="room-consent-check">
            <input v-model="form.cameraAgreed" name="cameraAgreed" type="checkbox" />
            이 방 멤버에게 카메라 영상 공유에 동의해요
          </label>
          <p class="hint">영상 서버를 사용하는 방에서는 공유 영상을 AI로 분석하고 녹화할 수 있어요.</p>
        </template>
      </fieldset>
    </div>

    <p class="room-join-error" role="alert" :hidden="!error">{{ error }}</p>
    <div class="schedule-actions">
      <button class="quiet-button" type="button" @click="back">
        {{ editing ? '수련방으로' : '문파로' }}
      </button>
      <button
        class="primary"
        type="submit"
        :disabled="!ready || loading || Boolean(loadError) || saving"
      >
        {{ editing ? '내 자리 저장' : '입장하기' }}
      </button>
    </div>
  </form>
</template>
