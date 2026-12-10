<script setup>
// 연무장 무인 옆의 영물(소백). 누르면 질문 입력창만 열리고, 답은 영물 위 말풍선으로 보여요.
import { nextTick, ref } from 'vue'
import spiritFox from '@/assets/yard/spirit-fox.svg'
import { PET_GREETING, PET_NAME, petReply } from '@/lib/petGuide'
import { useYardStore } from '@/stores/yard'

const yard = useYardStore()
const open = ref(false)
const question = ref('')
const reply = ref(null)
const input = ref(null)
const hopping = ref(0)

/**
 * 영물 누르기
 * 1. 닫혀 있으면 인사 말풍선과 입력창을 열고 입력창에 초점
 * 2. 열려 있으면 입력창과 말풍선 닫기
 */
async function toggle() {
  open.value = !open.value
  hopping.value += 1
  if (!open.value) {
    reply.value = null
    return
  }
  reply.value = { text: PET_GREETING }
  await nextTick()
  input.value?.focus()
}

/**
 * 질문 보내기
 * 1. 빈 질문은 무시
 * 2. 낱말로 안내를 찾아 말풍선에 표시하고 입력창 비우기
 */
function ask() {
  const text = question.value.trim()
  if (!text) return
  reply.value = { ...petReply(text), question: text }
  question.value = ''
  hopping.value += 1
}

function openGuide() {
  const { open: panel, tab } = reply.value
  yard.openPanel(panel, tab ? { tab } : {})
}

function close() {
  open.value = false
  reply.value = null
}
</script>

<template>
  <div class="spirit-pet" :class="{ talking: open }">
    <div v-if="reply" class="pet-bubble" role="status" aria-live="polite">
      <small v-if="reply.question">“{{ reply.question }}”</small>
      <p>{{ reply.text }}</p>
      <button v-if="reply.open" class="pet-bubble-link" type="button" @click="openGuide">
        {{ reply.label }} ›
      </button>
    </div>
    <button
      class="pet-body"
      type="button"
      data-spirit-pet
      :aria-expanded="String(open)"
      :aria-label="`${PET_NAME}에게 묻기`"
      @click="toggle"
    >
      <img :key="hopping" :src="spiritFox" alt="" />
      <span class="pet-name">{{ PET_NAME }}</span>
    </button>
    <form v-if="open" class="pet-ask" @submit.prevent="ask" @keydown.esc.prevent="close">
      <input
        ref="input"
        v-model="question"
        name="pet-question"
        :aria-label="`${PET_NAME}에게 물어볼 내용`"
        placeholder="무엇이든 물어보세요"
        autocomplete="off"
      />
      <button type="submit" aria-label="묻기">↵</button>
    </form>
  </div>
</template>
