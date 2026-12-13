# QuestPanel.vue · FC-QT-100-005

[원본](../../../frontend/src/components/panels/QuestPanel.vue) · [작업 기록](../README.md)

요청 중인 항목만 잠그고 응답 유실 시에도 다시 읽는다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
// 수정 · 요청 중인 항목만 잠그고 응답 유실 시에도 다시 읽는다
import { getQuests, claimQuest } from '@/api/quests'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
import { useAuthStore } from '@/stores/auth'

// … 기존 구현 생략
const board = ref(null)
const current = computed(() => board.value?.[tab.value])
const loading = ref(false)
const error = ref('')
const pending = ref(new Set())
const notice = ref('')
let generation = 0
let request
let timer

async function refresh() {
  clearTimeout(timer)
// … 기존 구현 생략
    if (!signal.aborted) loading.value = false
  }
}

async function claim(quest) {
  if (pending.value.has(quest.id)) return
  const session = generation
  pending.value.add(quest.id)
  notice.value = ''
  try {
    const result = await claimQuest(quest.id, current.value)
    if (session !== generation) return
    notice.value = result.granted ? `내공 +${result.reward}을 받았어요.` : '이미 받은 보상이에요.'
  } catch (cause) {
    if (session === generation) notice.value = errorMessage(cause, '수령 결과를 확인해 주세요.')
  } finally {
    if (session === generation) {
      await refresh()
      if (session === generation) pending.value.delete(quest.id)
    }
  }
}

function resume() {
  if (!document.hidden && auth.user) refresh()
}

watch(
  () => auth.user?.id,
  (id) => {
    generation++
    pending.value.clear()
    notice.value = ''
    request?.abort()
    clearTimeout(timer)
    board.value = null
    tab.value = 'daily'
    if (id) refresh()
// … 기존 구현 생략
  { immediate: true },
)
document.addEventListener('visibilitychange', resume)
onBeforeUnmount(() => {
  generation++
  document.removeEventListener('visibilitychange', resume)
  request?.abort()
  clearTimeout(timer)
})
</script>
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
    <p v-if="error" role="alert">
      {{ error }}
      <button class="side-text-button" type="button" @click="refresh">다시 시도</button>
    </p>
    <p v-if="notice" class="side-note" role="status">{{ notice }}</p>
    <template v-if="current">
      <div class="quest-summary">
        <p>
          {{ tab === 'daily' ? '오늘의 일일' : '이번 주 주간' }} 퀘스트
          <strong>{{ current.drawCount }}개</strong>
<!-- … 기존 구현 생략 -->
            <progress :aria-label="quest.title" :value="quest.current" :max="quest.goal"></progress>
            <small>{{ quest.current }}/{{ quest.goal }}{{ quest.unit }}</small>
          </div>
          <span class="quest-reward">내공 +{{ quest.reward }}</span>
          <button
            v-if="quest.status === 'CLAIMABLE'"
            type="button"
            class="primary quest-claim"
            :disabled="pending.has(quest.id)"
            @click="claim(quest)"
          >
            {{ pending.has(quest.id) ? '확인 중' : '받기' }}
          </button>
          <span v-else-if="quest.status === 'CLAIMED'" class="quest-state">받음</span>
          <span v-else class="quest-state">진행 중</span>
        </li>
      </ul>
    </template>
```
