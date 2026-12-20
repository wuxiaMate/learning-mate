<script setup>
import { computed, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { REALMS, TIERS, realmImage, realmMotions } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const growth = useGrowthStore()
const stage = computed(() => growth.stage)
const motions = computed(() => realmMotions(stage.value))
const learned = computed(() => motions.value.filter((motion) => motion.learned))
const playing = ref(null)
const turn = ref(0)
const span = computed(
  () => (stage.value.next?.at ?? stage.value.power) - REALMS[stage.value.index].required,
)
const progress = computed(() => stage.value.power - REALMS[stage.value.index].required)

/**
 * 동작 재생
 * 1. 동작을 고르지 않으면(얼굴 누르기) 익힌 동작을 차례로 선택
 * 2. 같은 동작을 다시 눌러도 애니메이션이 처음부터 재생되도록 회차 증가
 */
function play(motion) {
  const target = motion ?? learned.value[turn.value % learned.value.length]
  if (!target?.learned) return
  if (!motion) turn.value += 1
  playing.value = { ...target, run: (playing.value?.run ?? 0) + 1 }
}

/**
 * 1. 현재 경지와 비교해 통과·현재·잠금 상태 구분
 */
function realmState(index) {
  if (index < stage.value.index) return 'passed'
  return index === stage.value.index ? 'current' : 'locked'
}

/**
 * 1. 이전 경지 또는 도달한 세부 단계(하수·중수·고수)인지 판정
 */
function tierReached(index, tier) {
  return index < stage.value.index || (index === stage.value.index && stage.value.tier >= tier)
}
</script>

<template>
  <p v-if="!growth.summary" role="status">
    {{ growth.error ? '내공을 불러오지 못했어요.' : '내공 확인 중' }}
    <button v-if="growth.error" class="quiet-button" @click="growth.refresh">다시 시도</button>
  </p>
  <div v-else class="growth-layout side-data">
    <section class="growth-hero" aria-labelledby="growth-current">
      <button
        class="growth-figure"
        type="button"
        data-growth-face
        :aria-label="`얼굴을 눌러 동작 보기 (익힌 동작 ${learned.length}개)`"
        @click="play()"
      >
        <span class="growth-aura" aria-hidden="true"></span>
        <!-- 동작을 다시 재생해도 현재 경지의 전신 이미지를 사용한다. -->
        <img
          :key="playing?.run ?? 0"
          :data-realm="stage.realm.code"
          :src="realmImage(stage.realm)"
          alt=""
          :class="playing ? `motion-${playing.kind}` : 'motion-idle'"
        />
        <span v-if="playing" :key="'bubble' + playing.run" class="growth-motion-bubble">
          {{ playing.name }}
        </span>
        <span class="growth-face-hint">얼굴을 누르면 동작</span>
      </button>
      <div class="growth-current">
        <p class="growth-name">{{ nickname }}</p>
        <h3 id="growth-current">
          {{ stage.realm.name }} <span>{{ stage.label }}</span>
        </h3>
        <progress :value="progress" :max="span"></progress>
        <p class="growth-next">
          내공 {{ stage.power.toLocaleString() }} ·
          <template v-if="stage.next"
            >다음 <strong>{{ REALMS[stage.next.index].name }} {{ stage.next.label }}</strong
            >까지 {{ (stage.next.at - stage.power).toLocaleString() }}</template
          >
          <template v-else>최고 단계</template>
        </p>
      </div>
    </section>

    <section class="growth-track" aria-labelledby="growth-track-title">
      <h3 id="growth-track-title">성장 단계</h3>
      <p class="side-note">
        경지마다 하수 · 중수 · 고수 세 단계. 다음 경지에 오르면 외관이 바뀌어요.
      </p>
      <ol class="growth-realms">
        <li
          v-for="(realm, index) in REALMS"
          :key="realm.code"
          :class="`realm-${realmState(index)}`"
          :aria-current="index === stage.index ? 'step' : null"
        >
          <span class="growth-realm-level">{{ index + 1 }}</span>
          <strong>{{ realm.name }}</strong>
          <span class="growth-steps" aria-hidden="true">
            <i
              v-for="(tier, tierIndex) in TIERS"
              :key="tier.code"
              :class="{ reached: tierReached(index, tierIndex) }"
            ></i>
          </span>
          <small>{{ realm.required.toLocaleString() }}</small>
        </li>
      </ol>
    </section>

    <section class="growth-motions" aria-labelledby="growth-motion-title">
      <h3 id="growth-motion-title">{{ stage.realm.name }}에서 익히는 동작</h3>
      <ul>
        <li v-for="motion in motions" :key="motion.name" :class="{ locked: !motion.learned }">
          <span class="growth-motion-step">{{ motion.label }}</span>
          <strong>{{ motion.name }}</strong>
          <button
            v-if="motion.learned"
            class="side-text-button"
            type="button"
            :data-motion="motion.kind"
            @click="play(motion)"
          >
            ▶ 보기
          </button>
          <small v-else>내공 {{ motion.at.toLocaleString() }}에 습득</small>
        </li>
      </ul>
    </section>

    <section v-if="stage.nextRealm" class="growth-silhouette" aria-labelledby="growth-next-title">
      <h3 id="growth-next-title">다음 경지의 모습</h3>
      <div class="growth-silhouette-card">
        <!-- 다음 경지의 실제 외곽선을 보여 주고 색상은 기존 필터로 가린다. -->
        <img :src="realmImage(stage.nextRealm)" alt="" />
        <span aria-hidden="true">?</span>
      </div>
      <p>
        <strong>{{ stage.nextRealm.name }}</strong>
        <small>내공 {{ stage.nextRealm.required.toLocaleString() }}에 외관 변화</small>
      </p>
      <button class="quiet-button" type="button" @click="yard.openPanel('story')">
        영웅담 보기
      </button>
    </section>
  </div>
</template>
