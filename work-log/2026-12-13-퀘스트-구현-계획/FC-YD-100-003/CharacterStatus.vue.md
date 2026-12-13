# CharacterStatus.vue · FC-YD-100-003

[원본](../../../frontend/src/components/yard/CharacterStatus.vue) · [작업 기록](../README.md)

로그인·복귀·출관 변경 시 조회하고 다음 경지를 계산한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
// 왼쪽 위의 원형 무인 초상과 상태판: 무호, 문파, 현재 경지·단계, 다음 경지까지 남은 내공
// 누르면 무인 성장 두루마리(단계, 익힌 동작, 다음 경지 실루엣)를 열어요.
// 수정 · 로그인·복귀·출관 변경 시 조회하고 다음 경지를 계산한다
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
