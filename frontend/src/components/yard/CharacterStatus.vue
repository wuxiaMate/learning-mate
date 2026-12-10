<script setup>
// 왼쪽 위의 원형 무인 초상과 상태판: 무호, 문파, 현재 경지·단계, 다음 경지까지 남은 내공
// 누르면 무인 성장 두루마리(단계, 익힌 동작, 다음 경지 실루엣)를 열어요.
import { computed } from 'vue'
import { images } from '@/lib/assets'
import { SAMPLE_GROWTH, growthStage } from '@/lib/growth'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const stage = growthStage(SAMPLE_GROWTH.power)
const nextAt = stage.nextRealm?.required ?? stage.power
const remaining = nextAt - stage.power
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
        ><span>{{ SAMPLE_GROWTH.sect }}</span>
      </span>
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
      <span class="yard-rank-note">{{ stage.nextRealm?.name }}까지 내공 {{ remaining }}</span>
    </span>
  </button>
</template>
