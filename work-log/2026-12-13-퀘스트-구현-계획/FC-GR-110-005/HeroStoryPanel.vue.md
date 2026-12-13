# HeroStoryPanel.vue · FC-GR-110-005

[원본](../../../frontend/src/components/panels/HeroStoryPanel.vue) · [작업 기록](../README.md)

실제 내공의 단계에 맞춰 열 수 있는 쪽을 계산한다. 회원의 실제 경지에 따라 영웅담 열람 범위 갱신에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
// 수정 · 실제 내공의 단계에 맞춰 열 수 있는 쪽을 계산한다
import { computed, nextTick, ref, useId, watch } from 'vue'
import { images, staticPlaces } from '@/lib/assets'
import { REALMS } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { HERO_STORY } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const growth = useGrowthStore()
const stage = computed(() => growth.stage)
const pictures = { ...images, ...staticPlaces }
const opened = computed(
  () => HERO_STORY.filter((page) => stage.value.value + 1e-9 >= page.requires).length,
)
const index = ref(Math.max(0, opened.value - 1))
watch(opened, (count) => {
  index.value = Math.max(0, count - 1)
  closeLock()
})
const locked = ref(null)
const lockDialog = ref(null)
const lockTitle = useId()
const page = computed(() => HERO_STORY[index.value])

// … 기존 구현 생략
 */
async function go(step) {
  const target = index.value + step
  if (target < 0 || target >= HERO_STORY.length) return
  if (target >= opened.value) {
    locked.value = { page: HERO_STORY[target], need: requirement(HERO_STORY[target].requires) }
    await nextTick()
    lockDialog.value?.showModal()
    return
  }
// … 기존 구현 생략
function train() {
  closeLock()
  yard.openPanel('prepare')
}
</script>

<template>
  <p v-if="!growth.summary" role="status">
    {{ growth.error ? '내공을 불러오지 못했어요.' : '내공 확인 중' }}
    <button v-if="growth.error" class="quiet-button" @click="growth.refresh">다시 시도</button>
  </p>
  <article v-else class="story-layout" :aria-label="`${page.chapter} ${page.title}`">
    <header class="story-heading">
      <p>{{ page.chapter }}</p>
      <h3>{{ page.title }}</h3>
      <span>{{ index + 1 }} / {{ HERO_STORY.length }}</span>
    </header>
```
