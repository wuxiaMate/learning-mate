<script setup>
import { computed, onBeforeUnmount, watch } from 'vue'
import { realmImage } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { useTrainingStore } from '@/stores/training'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
/**
 * 닉네임 글자 크기 단계
 * 1. 6자 이상이면 'long': 작은 글자로 두 줄까지 감싸기
 * 2. 4~5자면 'medium': 한 단계 작은 글자로 한 줄 표시
 * 3. 그 외 기본 크기
 */
const nicknameLength = computed(() => {
  const length = [...nickname.value].length
  if (length >= 6) return 'long'
  return length >= 4 ? 'medium' : null
})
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
    <!-- 조회 전 기본 경지가 잠깐 노출되지 않도록 초상 자리는 유지하고 그림만 늦게 표시한다. -->
    <span class="yard-portrait" :data-realm="growth.look.realm.code" aria-hidden="true">
      <img v-if="growth.summary" :src="realmImage(growth.look.realm)" alt="" />
    </span>
    <span class="yard-character-info">
      <span class="yard-character-identity">
        <strong :data-length="nicknameLength">{{ nickname }}</strong
        ><span><img src="@/assets/icons/cherry_blossom.png" alt="" />화산문파</span>
        <small v-if="growth.summary" class="yard-rank-note"
          >입문 {{ growth.summary.joinedDays }}일째</small
        >
      </span>
      <span class="growth-loading" v-if="!growth.summary">{{
        growth.error ? '내공 조회 실패' : '내공 확인 중'
      }}</span>
      <span v-else class="growth-meter">
        <span class="yard-rank-line">
          <strong class="yard-rank">{{ stage.realm.name }}</strong>
          <span class="yard-stage">{{ stage.label }}</span>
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
        <span class="yard-rank-note"> 연속 수련 {{ growth.summary.streakDays }}일 </span>
      </span>
    </span>
  </button>
</template>
