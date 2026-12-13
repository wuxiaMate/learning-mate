# QuestPanel.vue · 선언부-주석

[원본](../../../frontend/src/components/panels/QuestPanel.vue) · [작업 기록](../README.md)

QuestPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getQuests, claimQuest } from '@/api/quests'
import { errorMessage } from '@/api/errors'
import { REALMS } from '@/lib/growth'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
import { useGrowthStore } from '@/stores/growth'
import { useAuthStore } from '@/stores/auth'
// … 기존 구현 생략
const notice = ref('')
let generation = 0
let request
let timer

// 수정 · QuestPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다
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
// … 기존 구현 생략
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
// … 기존 구현 생략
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
// … 기존 구현 생략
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
<!-- … 기존 구현 생략 -->
<template>
```
