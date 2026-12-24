<script setup>
// 연무장 무인 옆의 영물(소백). 질문과 답변은 캐릭터 발아래의 대화창에서 주고받아요.
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { askSobaek } from '@/api/sobaek'
import spiritFox from '@/assets/images/characters/sobaek/백여우/백여우 이미지.png'
import foxGreetFilm from '@/assets/images/characters/sobaek/백여우/greet.webm'
import foxGreetPicture from '@/assets/images/characters/sobaek/백여우/greet.webp'
import foxIdleFilm from '@/assets/images/characters/sobaek/백여우/idle.webm'
import foxIdlePicture from '@/assets/images/characters/sobaek/백여우/idle.webp'
import MotionFigure from '@/components/yard/MotionFigure.vue'
import { realmImage } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { useRoomsStore } from '@/stores/rooms'
import { PANEL_TITLES, useYardStore } from '@/stores/yard'

const foxIdle = { film: foxIdleFilm, picture: foxIdlePicture }
const foxGreet = { film: foxGreetFilm, picture: foxGreetPicture }

const PET_NAME = '소백'
const PET_GREETING = '무엇이 궁금하신가요? 일정, 폐관 수련, 퀘스트처럼 물어봐 주세요.'
const PET_CALLS = [
  '물어보고 싶은 거\n있냥~',
  '궁금한 건 나한테\n물어보라냥~',
  '오늘 수련은\n어떻게 할 거냥~',
]
const CALL_INTERVAL = 10_000
const CALL_DURATION = 4_000

const growth = useGrowthStore()
const yard = useYardStore()
const rooms = useRoomsStore()
const open = ref(false)
const question = ref('')
const asked = ref('')
const reply = ref(null)
const input = ref(null)
const figure = ref(null)
const pending = ref(false)
const call = ref('')
let request = null
let callCount = 0
let callTimer = null
let callEndTimer = null

/**
 * 소백이 먼저 말 걸기
 * 1. 대화 중이거나 다른 창이 열려 있거나 탭이 가려져 있으면 이번 차례는 건너뜀
 * 2. 준비한 문구를 차례대로 작은 말풍선에 표시
 * 3. 정해진 시간이 지나면 숨김
 */
function callOut() {
  if (open.value || yard.panel.open || document.hidden) return
  call.value = PET_CALLS[callCount++ % PET_CALLS.length]
  callEndTimer = window.setTimeout(() => (call.value = ''), CALL_DURATION)
}

/**
 * 영물 누르기
 * 1. 인사 동작 재생
 * 2. 닫혀 있으면 소백의 인사로 대화창을 열고 입력창에 초점
 * 3. 열려 있으면 대화창 닫기
 */
async function toggle() {
  figure.value?.play()
  if (open.value) {
    close()
    return
  }
  open.value = true
  call.value = ''
  reply.value = { text: PET_GREETING }
  await nextTick()
  input.value?.focus({ preventScroll: true })
}

/**
 * 질문 보내기
 * 1. 빈 질문이나 답변 대기 중이면 무시
 * 2. 보낸 질문은 내 입력창에 남기고 소백 자리에는 대기 문구 표시
 * 3. 답변이 오면 대기 문구를 백엔드가 결정한 문장과 목적지로 교체
 * 4. 실패하면 안내 문구로 교체하고 질문을 다시 보낼 수 있게 복원
 */
async function ask() {
  const text = question.value.trim()
  if (!text || pending.value) return
  const previousQuestion = reply.value?.type === 'clarify' ? asked.value : null
  const activeRequest = new AbortController()
  request = activeRequest
  pending.value = true
  reply.value = { text: '소백이 안내를 찾고 있어요.' }
  asked.value = text
  question.value = ''
  try {
    const answer = await askSobaek(
      {
        question: text,
        previousQuestion,
        panel: yard.panel.open ? yard.panel.name : null,
        previousPanel: yard.panel.open ? null : yard.panel.name || null,
        roomId: rooms.currentRoom || null,
      },
      activeRequest.signal,
    )
    if (request === activeRequest) {
      const navigation = answer.type === 'guide' ? registeredNavigation(answer.navigation) : null
      reply.value = { type: answer.type, text: answer.text, navigation }
    }
  } catch (cause) {
    if (request === activeRequest) {
      reply.value = {
        text: errorMessage(cause, '소백이 지금 답변할 수 없어요. 잠시 후 다시 시도해 주세요.'),
      }
      question.value = text
    }
  } finally {
    if (request === activeRequest) {
      request = null
      pending.value = false
    }
  }
}

/** 기존 패널과 제한된 옵션만 이동 버튼으로 표시한다. */
function registeredNavigation(destination) {
  if (!destination) return null
  const { panel, tab, directory, roomId } = destination
  if (!Object.hasOwn(PANEL_TITLES, panel)) return null
  if (panel === 'taxonomy') {
    if (!['subjects', 'exams'].includes(tab)) return null
    return { panel, options: { tab }, label: tab === 'subjects' ? '과목 탭' : '시험 탭' }
  }
  if (panel === 'together-room') {
    if (!roomId) return null
    return { panel, options: { key: roomId }, label: PANEL_TITLES[panel] }
  }
  if (panel === 'together' && directory) {
    return { panel, options: { directory: true }, label: '문파 방 목록' }
  }
  return { panel, options: {}, label: PANEL_TITLES[panel] }
}

/** 사용자가 눌렀을 때에만 앱의 기존 화면 진입 흐름을 실행한다. */
function openGuide() {
  const navigation = reply.value?.navigation
  if (!navigation) return
  close()
  yard.openPanel(navigation.panel, navigation.options)
}

/** 닫힌 대화창에 늦게 도착한 응답이 다시 표시되지 않게 한다. */
function close() {
  request?.abort()
  request = null
  pending.value = false
  open.value = false
  asked.value = ''
  reply.value = null
}

onMounted(() => {
  callOut()
  callTimer = window.setInterval(callOut, CALL_INTERVAL)
})
onBeforeUnmount(() => {
  window.clearInterval(callTimer)
  window.clearTimeout(callEndTimer)
  close()
})
</script>

<template>
  <div class="spirit-pet" @keydown.esc="open && close()">
    <div class="pet-stage">
      <slot />
      <button
        class="pet-body"
        type="button"
        data-spirit-pet
        :aria-expanded="String(open)"
        :aria-label="`${PET_NAME}에게 묻기`"
        @click="toggle"
      >
        <MotionFigure ref="figure" :still="spiritFox" :idle="foxIdle" :action="foxGreet" />
        <span class="pet-name">{{ PET_NAME }}</span>
        <Transition name="pet-call">
          <span v-if="call" class="pet-call">{{ call }}</span>
        </Transition>
      </button>
    </div>
    <!-- 왼쪽 위의 소백과 오른쪽 아래의 내 무인이 마주 보고 말하는 배치 -->
    <section v-if="open" class="pet-chat" :aria-label="`${PET_NAME}과의 대화`">
      <span class="yard-portrait pet-chat-fox" aria-hidden="true">
        <img :src="spiritFox" alt="" />
      </span>
      <div class="pet-chat-reply" tabindex="0" :aria-label="`${PET_NAME}의 말`">
        <span role="status" aria-live="polite">{{ reply.text }}</span>
        <button v-if="reply.navigation" class="pet-chat-link" type="button" @click="openGuide">
          {{ reply.navigation.label }} 열기 ›
        </button>
      </div>
      <!-- 보낸 질문은 안내 문구 자리에 남겨 두고, 새로 입력하면 바로 바뀌게 한다. -->
      <form class="pet-ask" :class="{ asked }" @submit.prevent="ask">
        <input
          ref="input"
          v-model="question"
          name="pet-question"
          :aria-label="`${PET_NAME}에게 물어볼 내용`"
          :placeholder="asked || '무엇이든 물어보세요'"
          autocomplete="off"
          maxlength="500"
        />
        <button type="submit" aria-label="묻기" :disabled="pending">↵</button>
      </form>
      <span class="yard-portrait" :data-realm="growth.look.realm.code" aria-hidden="true">
        <img v-if="growth.summary" :src="realmImage(growth.look.realm)" alt="" />
      </span>
    </section>
  </div>
</template>
