# QuestPanel.vue · FC-TR-120-023

[원본](../../../frontend/src/components/panels/QuestPanel.vue) · [작업 기록](../README.md)

서버 승급 결과에만 경지명과 애니메이션을 표시한다. 경지 도달 시 최초 수령에만 승급 연출 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getQuests, claimQuest } from '@/api/quests'
import { errorMessage } from '@/api/errors'
// 수정 · 서버 승급 결과에만 경지명과 애니메이션을 표시한다
import { REALMS } from '@/lib/growth'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
import { useAuthStore } from '@/stores/auth'

defineProps(PANEL_PROPS)
// … 기존 구현 생략
const current = computed(() => board.value?.[tab.value])
const loading = ref(false)
const error = ref('')
const pending = ref(new Set())
const promotion = ref('')
const notice = ref('')
let generation = 0
let request
let timer

// … 기존 구현 생략
async function claim(quest) {
  if (pending.value.has(quest.id)) return
  const session = generation
  pending.value.add(quest.id)
  promotion.value = ''
  notice.value = ''
  try {
    const result = await claimQuest(quest.id, current.value)
    if (session !== generation) return
    if (result.granted && result.promotion) {
      promotion.value = REALMS.find((realm) => realm.code === result.promotion)?.name
    }
    notice.value = result.granted ? `내공 +${result.reward}을 받았어요.` : '이미 받은 보상이에요.'
  } catch (cause) {
    if (session === generation) notice.value = errorMessage(cause, '수령 결과를 확인해 주세요.')
  } finally {
    if (session === generation) {
// … 기존 구현 생략
function resume() {
  if (!document.hidden && auth.user) refresh()
}
// … 기존 구현 생략
  () => auth.user?.id,
  (id) => {
    generation++
    pending.value.clear()
    promotion.value = ''
    notice.value = ''
    request?.abort()
    clearTimeout(timer)
    board.value = null
    tab.value = 'daily'
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
    <p v-if="error" role="alert">
      {{ error }}
      <button class="side-text-button" type="button" @click="refresh">다시 시도</button>
    </p>
    <strong v-if="promotion" class="quest-promotion" role="status"
      >{{ promotion }} 경지에 올랐어요!</strong
    >
    <p v-if="notice" class="side-note" role="status">{{ notice }}</p>
    <template v-if="current">
      <div class="quest-summary">
        <p>
          {{ tab === 'daily' ? '오늘의 일일' : '이번 주 주간' }} 퀘스트
<!-- … 기존 구현 생략 -->
      </ul>
    </template>
  </div>
</template>

<style scoped>
.quest-promotion {
  color: var(--cinnabar);
  text-align: center;
}
@media (prefers-reduced-motion: no-preference) {
  .quest-promotion {
    animation: rise 600ms ease-out;
  }
  @keyframes rise {
    from {
      opacity: 0;
      transform: translateY(8px);
    }
  }
}
</style>
```
