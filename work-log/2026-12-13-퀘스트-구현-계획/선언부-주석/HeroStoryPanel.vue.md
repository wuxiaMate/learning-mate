# HeroStoryPanel.vue · 선언부-주석

[원본](../../../frontend/src/components/panels/HeroStoryPanel.vue) · [작업 기록](../README.md)

HeroStoryPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { images, staticPlaces } from '@/lib/assets'
import { REALMS, stepPower } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { HERO_STORY } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'
// … 기존 구현 생략
const lockDialog = ref(null)
const lockTitle = useId()
const page = computed(() => HERO_STORY[index.value])

// 수정 · HeroStoryPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다
/**
 * 1. 이야기 속 이름 자리에 현재 회원 무호 대입
 */
function fill(text) {
  return text.replaceAll('{name}', nickname.value)
}

/**
 * 1. 장면별 배경 이미지와 위치·크기 조합
 */
function cutStyle(cut) {
  return {
    backgroundImage: `url(${pictures[cut.image]})`,
    backgroundPosition: cut.position,
    backgroundSize: cut.size,
// … 기존 구현 생략
async function go(step) {
  const target = index.value + step
  if (target < 0 || target >= HERO_STORY.length) return
// … 기존 구현 생략
  }
  index.value = target
}

/**
 * 1. 잠금 안내 창 닫기 및 대상 초기화
 */
function closeLock() {
  lockDialog.value?.close()
  locked.value = null
}

/**
 * 1. 잠금 안내 종료 후 수련 준비 화면 열기
 */
function train() {
  closeLock()
  yard.openPanel('prepare')
}
</script>
<!-- … 기존 구현 생략 -->
<template>
```
