# CharacterStatus.vue · 선언부-주석

[원본](../../../frontend/src/components/yard/CharacterStatus.vue) · [작업 기록](../README.md)

CharacterStatus.vue의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
// 수정 · CharacterStatus.vue의 검증 또는 표시 흐름을 선언부에서 설명한다
<script setup>
import { computed, onBeforeUnmount, watch } from 'vue'
import { images } from '@/lib/assets'
import { useGrowthStore } from '@/stores/growth'
import { useTrainingStore } from '@/stores/training'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const growth = useGrowthStore()
const training = useTrainingStore()
const stage = computed(() => growth.stage)
const nextAt = computed(() => stage.value.nextRealm?.required ?? stage.value.power)
const remaining = computed(() => nextAt.value - stage.value.power)

watch([() => auth.user?.id, () => training.result], () => growth.refresh(), { immediate: true })
/**
 * 1. 탭으로 돌아오면 다른 기기의 수령 결과를 포함한 성장 정보 재조회
 */
function resume() {
  if (!document.hidden) growth.refresh()
}
document.addEventListener('visibilitychange', resume)
onBeforeUnmount(() => document.removeEventListener('visibilitychange', resume))
</script>

<template>
  <button
    class="yard-character-status"
    type="button"
    data-open="growth"
    aria-label="캐릭터 상태 · 무인 성장 보기"
    @click="yard.openPanel('growth')"
  >
    <span class="yard-portrait" aria-hidden="true"><img :src="images.trainee" alt="" /></span>
    <span class="yard-character-info">
      <span class="yard-character-identity">
        <strong>{{ nickname }}</strong
        ><span>화산문파</span>
      </span>
      <span v-if="!growth.summary">{{ growth.error ? '내공 조회 실패' : '내공 확인 중' }}</span>
      <template v-else>
        <span class="yard-rank-line">
          <strong class="yard-rank">{{ stage.realm.name }}</strong>
          <span class="yard-stage">{{ stage.label }}단계</span>
        </span>
        <progress
          :value="stage.power"
          :max="nextAt"
          :aria-label="`내공 ${stage.power.toLocaleString()} / ${nextAt.toLocaleString()}`"
        >
          {{ stage.power.toLocaleString() }} / {{ nextAt.toLocaleString() }}
        </progress>
        <span class="yard-rank-note">
          {{ stage.nextRealm ? stage.nextRealm.name + '까지 내공 ' + remaining : '최고 경지' }}
        </span>
      </template>
    </span>
  </button>
</template>
```
