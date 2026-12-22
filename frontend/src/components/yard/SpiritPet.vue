<script setup>
// 연무장 무인 옆의 영물(소백). 질문과 답변은 캐릭터 위의 대화 영역에서 보여요.
import { nextTick, onBeforeUnmount, ref } from 'vue'
import { askSobaek } from '@/api/sobaek'
import spiritFox from '@/assets/images/characters/sobaek/백여우/백여우 이미지.png'
import foxGreet from '@/assets/images/characters/sobaek/백여우/greet.webm'
import foxIdle from '@/assets/images/characters/sobaek/백여우/idle.webm'
import MotionFigure from '@/components/yard/MotionFigure.vue'
import { useRoomsStore } from '@/stores/rooms'
import { PANEL_TITLES, useYardStore } from '@/stores/yard'

const PET_NAME = '소백'
const PET_GREETING = '무엇이 궁금하신가요? 일정, 폐관 수련, 퀘스트처럼 물어봐 주세요.'

const yard = useYardStore()
const rooms = useRoomsStore()
const open = ref(false)
const question = ref('')
const reply = ref(null)
const input = ref(null)
const figure = ref(null)
const pending = ref(false)
let request = null

/**
 * 영물 누르기
 * 1. 인사 동작 재생
 * 2. 닫혀 있으면 인사 말풍선과 입력창을 열고 입력창에 초점
 * 3. 열려 있으면 입력창과 말풍선 닫기
 */
async function toggle() {
  figure.value?.play()
  if (open.value) {
    close()
    return
  }
  open.value = true
  reply.value = { text: PET_GREETING }
  await nextTick()
  input.value?.focus({ preventScroll: true })
}

/**
 * 질문 보내기
 * 1. 빈 질문은 무시
 * 2. 백엔드가 결정한 문장과 목적지만 말풍선에 표시
 */
async function ask() {
  const text = question.value.trim()
  if (!text || pending.value) return
  const previousQuestion = reply.value?.type === 'clarify' ? reply.value.question : null
  const activeRequest = new AbortController()
  request = activeRequest
  pending.value = true
  reply.value = { text: '소백이 안내를 찾고 있어요.', question: text }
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
      reply.value = { type: answer.type, text: answer.text, question: text, navigation }
    }
  } catch {
    if (request === activeRequest) {
      reply.value = {
        text: '소백이 지금 답변할 수 없어요. 잠시 후 다시 시도해 주세요.',
        question: text,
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

/** 닫힌 말풍선에 늦게 도착한 응답이 다시 표시되지 않게 한다. */
function close() {
  request?.abort()
  request = null
  pending.value = false
  open.value = false
  reply.value = null
}

onBeforeUnmount(close)
</script>

<template>
  <div class="spirit-pet" @keydown.esc="open && close()">
    <!-- 질문 원문은 확인 질문에 넘길 수 있도록 상태에 두고, 말풍선에는 소백의 답만 보여준다. -->
    <div v-if="reply" class="pet-reply">
      <div class="pet-bubble">
        <p role="status" aria-live="polite">{{ reply.text }}</p>
        <button v-if="reply.navigation" class="pet-bubble-link" type="button" @click="openGuide">
          {{ reply.navigation.label }} 열기 ›
        </button>
      </div>
    </div>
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
      </button>
    </div>
    <form v-if="open" class="pet-ask" @submit.prevent="ask">
      <input
        ref="input"
        v-model="question"
        name="pet-question"
        :aria-label="`${PET_NAME}에게 물어볼 내용`"
        placeholder="무엇이든 물어보세요"
        autocomplete="off"
        maxlength="500"
      />
      <button type="submit" aria-label="묻기" :disabled="pending">↵</button>
    </form>
  </div>
</template>
