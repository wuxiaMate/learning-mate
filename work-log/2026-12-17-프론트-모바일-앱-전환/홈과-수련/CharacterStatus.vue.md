# 무인 상태와 성장

[원본 frontend/src/components/yard/CharacterStatus.vue](../../../frontend/src/components/yard/CharacterStatus.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

실제 무호와 단계, 다음 경지까지 남은 내공을 보여 주고 초상에서 성장으로 이동한다.

## 핵심 코드

```vue
<!-- 수정 · 무인 상태와 성장 -->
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
// ... 기존 구현 생략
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
        ><span><img src="@/assets/icons/cherry_blossom.png" alt="" />화산문파</span>
      </span>
      <span class="growth-loading" v-if="!growth.summary">{{
        growth.error ? '내공 조회 실패' : '내공 확인 중'
      }}</span>
      <span v-else class="growth-meter">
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
      </span>
    </span>
  </button>
</template>
```
