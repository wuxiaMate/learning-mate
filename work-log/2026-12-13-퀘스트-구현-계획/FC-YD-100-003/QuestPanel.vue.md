# QuestPanel.vue · FC-YD-100-003

[원본](../../../frontend/src/components/panels/QuestPanel.vue) · [작업 기록](../README.md)

성장 상태를 반영하고 응답 유실 시 재조회한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getQuests, claimQuest } from '@/api/quests'
import { errorMessage } from '@/api/errors'
import { REALMS } from '@/lib/growth'
import { PANEL_PROPS } from '@/lib/panel'
import { completedCount, refreshDelay } from '@/lib/quests'
// 수정 · 성장 상태를 반영하고 응답 유실 시 재조회한다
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
// … 기존 구현 생략
}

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
    notice.value = result.granted ? `내공 +${result.reward}을 받았어요.` : '이미 받은 보상이에요.'
  } catch (cause) {
    if (auth.user?.id === owner) growth.refresh()
    if (session === generation) notice.value = errorMessage(cause, '수령 결과를 확인해 주세요.')
  } finally {
    if (session === generation) {
      await refresh()
      if (session === generation) pending.value.delete(quest.id)
<!-- … 기존 구현 생략 -->
<template>
```
