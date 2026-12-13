<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getQuests, claimQuest } from '@/api/quests'
import { errorMessage } from '@/api/errors'
import { REALMS } from '@/lib/growth'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
import { useGrowthStore } from '@/stores/growth'
import { useAuthStore } from '@/stores/auth'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const growth = useGrowthStore()
const tab = ref('daily')
const board = ref(null)
const current = computed(() => board.value?.[tab.value])
const loading = ref(false)
const error = ref('')
const pending = ref(new Set())
const promotion = ref('')
const notice = ref('')
let generation = 0
let request
let timer

/**
 * 1. 기존 요청과 만료 타이머 취소
 * 2. 현재 회원의 최신 응답만 반영하고 서버 자정에 재조회 예약
 * 3. 실패 시 재시도 안내 표시
 */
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

/**
 * 1. 같은 항목의 중복 요청 차단 후 기간과 코드 전송
 * 2. 최초 지급에만 승급 표시, 계정이 바뀌면 이전 화면 갱신 생략
 * 3. 응답 유실 시 성장과 목록 재조회
 */
async function claim(quest) {
  if (pending.value.has(quest.id)) return
  const owner = auth.user?.id
  const session = generation
  pending.value.add(quest.id)
  promotion.value = ''
  notice.value = ''
  try {
    const result = await claimQuest(quest.id, current.value)
    growth.apply(owner, result.growth)
    if (session !== generation) return
    if (result.granted && result.promotion) {
      promotion.value = REALMS.find((realm) => realm.code === result.promotion)?.name
    }
    notice.value = result.granted ? `내공 ${result.reward} 획득!` : '이미 받은 보상이에요.'
  } catch (cause) {
    if (auth.user?.id === owner) growth.refresh()
    if (session === generation) notice.value = errorMessage(cause, '수령 결과를 확인해 주세요.')
  } finally {
    if (session === generation) {
      await refresh()
      if (session === generation) pending.value.delete(quest.id)
    }
  }
}

/**
 * 1. 로그인한 회원의 탭이 다시 보이면 목록 재조회
 */
function resume() {
  if (!document.hidden && auth.user) refresh()
}

watch(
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
    if (id) refresh()
  },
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

<template>
  <div class="quest-layout side-data">
    <div class="subject-tabs" role="tablist" aria-label="퀘스트 종류">
      <button
        id="quest-daily-tab"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === 'daily'"
        @click="tab = 'daily'"
      >
        일일 퀘스트
      </button>
      <button
        id="quest-weekly-tab"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === 'weekly'"
        @click="tab = 'weekly'"
      >
        주간 퀘스트
      </button>
    </div>
    <p v-if="loading && !current" role="status">퀘스트를 불러오는 중이에요.</p>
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
