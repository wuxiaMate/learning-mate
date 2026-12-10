<script setup>
import { computed, ref } from 'vue'
import { images } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'
import { REALMS, SAMPLE_GROWTH, growthStage, realmMotions, stageLabel } from '@/lib/growth'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const stage = growthStage(SAMPLE_GROWTH.power)
const motions = realmMotions(stage)
const learned = motions.filter((motion) => motion.learned)
const playing = ref(null)
const turn = ref(0)
const span = (stage.next?.at ?? stage.power) - REALMS[stage.index].required
const progress = stage.power - REALMS[stage.index].required

/**
 * 동작 재생
 * 1. 동작을 고르지 않으면(얼굴 누르기) 익힌 동작을 차례로 선택
 * 2. 같은 동작을 다시 눌러도 애니메이션이 처음부터 재생되도록 회차 증가
 */
function play(motion) {
  const target = motion ?? learned[turn.value % learned.length]
  if (!target?.learned) return
  if (!motion) turn.value += 1
  playing.value = { ...target, run: (playing.value?.run ?? 0) + 1 }
}

function realmState(index) {
  if (index < stage.index) return 'passed'
  return index === stage.index ? 'current' : 'locked'
}

function stepReached(index, step) {
  return index < stage.index || (index === stage.index && stage.step >= step)
}
</script>

<template>
  <div class="growth-layout side-data">
    <section class="growth-hero" aria-labelledby="growth-current">
      <button
        class="growth-figure"
        type="button"
        data-growth-face
        :aria-label="`얼굴을 눌러 동작 보기 (익힌 동작 ${learned.length}개)`"
        @click="play()"
      >
        <span class="growth-aura" aria-hidden="true"></span>
        <img
          :key="playing?.run ?? 0"
          :src="images.trainee"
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
          {{ stage.realm.name }} <span>{{ stage.label }}단계</span>
        </h3>
        <progress :value="progress" :max="span"></progress>
        <p class="growth-next">
          내공 {{ stage.power.toLocaleString() }} · 다음
          <strong>{{ stage.next.label }}단계</strong>까지
          {{ (stage.next.at - stage.power).toLocaleString() }}
        </p>
      </div>
    </section>

    <section class="growth-track" aria-labelledby="growth-track-title">
      <h3 id="growth-track-title">성장 단계</h3>
      <p class="side-note">
        경지 1~8마다 x.3 · x.6 · x.9 세 단계. 다음 정수 단계에서 외관이 바뀌어요.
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
            <i v-for="step in 3" :key="step" :class="{ reached: stepReached(index, step) }"></i>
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

    <section class="growth-silhouette" aria-labelledby="growth-next-title">
      <h3 id="growth-next-title">다음 경지의 모습</h3>
      <div class="growth-silhouette-card">
        <img :src="images.trainee" alt="" />
        <span aria-hidden="true">?</span>
      </div>
      <p>
        <strong>{{ stageLabel(stage.index + 1, 0) }} · {{ stage.nextRealm.name }}</strong>
        <small>내공 {{ stage.nextRealm.required.toLocaleString() }}에 외관 변화</small>
      </p>
      <button class="quiet-button" type="button" @click="yard.openPanel('story')">
        영웅담 보기
      </button>
    </section>
  </div>
</template>
