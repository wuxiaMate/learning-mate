# GrowthPanel.vue · 선언부-주석

[원본](../../../frontend/src/components/panels/GrowthPanel.vue) · [작업 기록](../README.md)

GrowthPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, ref } from 'vue'
import { images } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'
import { REALMS, realmMotions, stageLabel } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'
// … 기존 구현 생략
function play(motion) {
  const target = motion ?? learned.value[turn.value % learned.value.length]
  if (!target?.learned) return
  if (!motion) turn.value += 1
  playing.value = { ...target, run: (playing.value?.run ?? 0) + 1 }
}

// 수정 · GrowthPanel.vue의 검증 또는 표시 흐름을 선언부에서 설명한다
/**
 * 1. 현재 경지와 비교해 통과·현재·잠금 상태 구분
 */
function realmState(index) {
  if (index < stage.value.index) return 'passed'
  return index === stage.value.index ? 'current' : 'locked'
}

/**
 * 1. 이전 경지 또는 도달한 세부 단계인지 판정
 */
function stepReached(index, step) {
  return index < stage.value.index || (index === stage.value.index && stage.value.step >= step)
}
</script>

<template>
```
