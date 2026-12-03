<script setup>
// 왼쪽 위의 원형 무인 초상과 상태판: 무호, 문파, 현재 경지, 다음 경지까지 남은 내공
import { computed } from 'vue'
import { images } from '@/lib/assets'
import { useAuthStore } from '@/stores/auth'

// TODO(API 연결): 무인 성장 API가 생기면 경지와 내공을 받아 와요. 지금은 시안의 값이에요.
const GROWTH = { sect: '화산문파', rank: '삼류', power: 680, nextAt: 1000, nextRank: '이류' }

const auth = useAuthStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const remaining = GROWTH.nextAt - GROWTH.power
</script>

<template>
  <div class="yard-character-status" role="group" aria-label="캐릭터 상태">
    <span class="yard-portrait" aria-hidden="true"><img :src="images.trainee" alt="" /></span>
    <span class="yard-character-info">
      <span class="yard-character-identity">
        <strong>{{ nickname }}</strong
        ><span>{{ GROWTH.sect }}</span>
      </span>
      <strong class="yard-rank">{{ GROWTH.rank }}</strong>
      <progress
        :value="GROWTH.power"
        :max="GROWTH.nextAt"
        :aria-label="`내공 ${GROWTH.power.toLocaleString()} / ${GROWTH.nextAt.toLocaleString()}`"
      >
        {{ GROWTH.power.toLocaleString() }} / {{ GROWTH.nextAt.toLocaleString() }}
      </progress>
      <span class="yard-rank-note">{{ GROWTH.nextRank }}까지 내공 {{ remaining }}</span>
    </span>
  </div>
</template>
