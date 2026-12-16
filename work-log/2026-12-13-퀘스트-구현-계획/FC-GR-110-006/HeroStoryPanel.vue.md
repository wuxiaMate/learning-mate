# HeroStoryPanel.vue · FC-GR-110-006

[원본](../../../frontend/src/components/panels/HeroStoryPanel.vue) · [작업 기록](../README.md)

다음 세부 단계 대신 해당 장에 필요한 누적 내공과 비교한다. 잠긴 장의 실제 필요 내공과 해금 경계 반영에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { images, staticPlaces } from '@/lib/assets'
// 수정 · 다음 세부 단계 대신 해당 장에 필요한 누적 내공과 비교한다
import { REALMS, stepPower } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { HERO_STORY } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'
// … 기존 구현 생략
const growth = useGrowthStore()
const stage = computed(() => growth.stage)
const pictures = { ...images, ...staticPlaces }
const opened = computed(
  () => HERO_STORY.filter((page) => growth.stage.power >= requirement(page.requires).power).length,
)
const index = ref(Math.max(0, opened.value - 1))
watch(opened, (count) => {
  index.value = Math.max(0, count - 1)
  closeLock()
// … 기존 구현 생략
function cutStyle(cut) {
  return {
    backgroundImage: `url(${pictures[cut.image]})`,
// … 기존 구현 생략
    backgroundSize: cut.size,
  }
}

/** 1. 장의 필요 단계에서 경지와 세부 단계 분리 후 해당 누적 내공 계산 */
function requirement(value) {
  const level = Math.floor(value + 1e-9)
  const step = Math.round((value - level) / 0.3)
  const realm = REALMS[level - 1].name
  return {
    power: stepPower(level - 1, step),
    label: step ? `${level}.${step * 3}` : String(level),
    realm,
  }
}

/**
 * 장 넘기기
 * 1. 처음·끝을 벗어나면 무시
// … 기존 구현 생략
function train() {
  closeLock()
  yard.openPanel('prepare')
<!-- … 기존 구현 생략 -->
<template>
<!-- … 기존 구현 생략 -->
          다음 장은 <strong>{{ locked.need.realm }} {{ locked.need.label }}단계</strong>를 채워야
          열려요.
        </p>
        <p class="story-lock-progress">
          지금 {{ stage.label }}단계 · 내공
          {{ (locked.need.power - stage.power).toLocaleString() }} 더 쌓기
        </p>
        <div class="schedule-actions">
          <button class="quiet-button" type="button" @click="closeLock">닫기</button>
          <button class="primary" type="button" @click="train">수련하러 가기</button>
        </div>
```
