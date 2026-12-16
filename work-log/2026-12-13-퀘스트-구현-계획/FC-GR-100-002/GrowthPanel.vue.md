# GrowthPanel.vue · FC-GR-100-002

[원본](../../../frontend/src/components/panels/GrowthPanel.vue) · [작업 기록](../README.md)

공용 내공으로 단계와 습득 동작을 계산하고 마지막 경지를 처리한다. 성장 단계와 동작을 실시간 내공에 연결에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```vue
<script setup>
import { computed, ref } from 'vue'
import { images } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'
// 수정 · 공용 내공으로 단계와 습득 동작을 계산하고 마지막 경지를 처리한다
import { REALMS, realmMotions, stageLabel } from '@/lib/growth'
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

function realmState(index) {
  if (index < stage.value.index) return 'passed'
  return index === stage.value.index ? 'current' : 'locked'
}

function stepReached(index, step) {
  return index < stage.value.index || (index === stage.value.index && stage.value.step >= step)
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
<!-- … 기존 구현 생략 -->
          {{ stage.realm.name }} <span>{{ stage.label }}단계</span>
        </h3>
        <progress :value="progress" :max="span"></progress>
        <p class="growth-next">
          내공 {{ stage.power.toLocaleString() }} ·
          <template v-if="stage.next"
            >다음 <strong>{{ stage.next.label }}단계</strong>까지
            {{ (stage.next.at - stage.power).toLocaleString() }}</template
          >
          <template v-else>최고 단계</template>
        </p>
      </div>
    </section>

    <section class="growth-track" aria-labelledby="growth-track-title">
<!-- … 기존 구현 생략 -->
        </li>
      </ul>
    </section>

    <section v-if="stage.nextRealm" class="growth-silhouette" aria-labelledby="growth-next-title">
      <h3 id="growth-next-title">다음 경지의 모습</h3>
      <div class="growth-silhouette-card">
        <img :src="images.trainee" alt="" />
        <span aria-hidden="true">?</span>
      </div>
```
