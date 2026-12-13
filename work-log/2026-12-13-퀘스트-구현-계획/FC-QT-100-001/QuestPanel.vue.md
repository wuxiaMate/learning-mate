# QuestPanel.vue · FC-QT-100-001

[원본](../../../frontend/src/components/panels/QuestPanel.vue) · [작업 기록](../README.md)

열 때와 탭 복귀·만료 때 재조회하고 기존 요청을 취소한다. 서버 기준 일일·주간 탭과 자정 갱신 연결에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
// 수정 · 열 때와 탭 복귀·만료 때 재조회하고 기존 요청을 취소한다
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getQuests } from '@/api/quests'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
import { useAuthStore } from '@/stores/auth'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const tab = ref('daily')
const board = ref(null)
const current = computed(() => board.value?.[tab.value])
const loading = ref(false)
const error = ref('')
let request
let timer

async function refresh() {
  clearTimeout(timer)
  request?.abort()
  request = new AbortController()
  const { signal } = request
  error.value = ''
  loading.value = true
  try {
    const result = await getQuests(signal)
    if (signal.aborted) return
    board.value = result
    timer = setTimeout(refresh, refreshDelay(result))
  } catch (cause) {
    if (!signal.aborted) error.value = errorMessage(cause, '퀘스트를 불러오지 못했어요.')
  } finally {
    if (!signal.aborted) loading.value = false
  }
}

function resume() {
  if (!document.hidden && auth.user) refresh()
}

watch(
  () => auth.user?.id,
  (id) => {
    request?.abort()
    clearTimeout(timer)
    board.value = null
    tab.value = 'daily'
    if (id) refresh()
  },
  { immediate: true },
)
document.addEventListener('visibilitychange', resume)
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', resume)
  request?.abort()
  clearTimeout(timer)
})
</script>

<template>
  <div class="quest-layout side-data">
    <div class="subject-tabs" role="tablist" aria-label="퀘스트 종류">
<!-- … 기존 구현 생략 -->
      >
        주간 퀘스트
      </button>
    </div>
    <p v-if="loading && !current" role="status">퀘스트를 불러오는 중이에요.</p>
    <p v-if="error" role="alert">
      {{ error }}
      <button class="side-text-button" type="button" @click="refresh">다시 시도</button>
    </p>
    <template v-if="current">
      <div class="quest-summary">
        <p>
          {{ tab === 'daily' ? '오늘의 일일' : '이번 주 주간' }} 퀘스트
          <strong>{{ current.drawCount }}개</strong>
          <small
            >· {{ current.candidateCount }}개 중 {{ tab === 'daily' ? '매일' : '월요일' }} 0시에
            새로 뽑혀요
            <template v-if="tab === 'weekly'">({{ current.daysLeft }}일 남음)</template>
          </small>
        </p>
        <span class="quest-count"
          >{{ completedCount(current.quests) }}/{{ current.drawCount }} 완료</span
        >
      </div>
      <p class="side-note">순공 30분 이상인 수련만 종료일 기준으로 반영해요. (한국 시간)</p>
      <ul
        class="quest-list"
        :class="{ 'quest-list-weekly': tab === 'weekly' }"
        role="tabpanel"
        :aria-labelledby="`quest-${tab}-tab`"
        :aria-busy="loading"
      >
        <li
          v-for="quest in current.quests"
          :key="quest.id"
          :class="{ done: quest.status !== 'IN_PROGRESS', claimed: quest.status === 'CLAIMED' }"
        >
          <span class="quest-mark" aria-hidden="true"></span>
          <div class="quest-body">
            <strong>{{ quest.title }}</strong>
            <progress :aria-label="quest.title" :value="quest.current" :max="quest.goal"></progress>
            <small>{{ quest.current }}/{{ quest.goal }}{{ quest.unit }}</small>
          </div>
          <span class="quest-reward">내공 +{{ quest.reward }}</span>
          <span v-if="quest.status === 'CLAIMABLE'" class="quest-state">받기 가능</span>
          <span v-else-if="quest.status === 'CLAIMED'" class="quest-state">받음</span>
          <span v-else class="quest-state">진행 중</span>
        </li>
      </ul>
    </template>
  </div>
</template>
```
