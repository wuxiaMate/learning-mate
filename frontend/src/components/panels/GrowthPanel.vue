<script setup>
import { computed, ref, watch } from 'vue'
import { errorMessage } from '@/api/errors'
import { PANEL_PROPS } from '@/lib/panel'
import { REALMS, TIERS, realmImage, realmMotion, realmVideo } from '@/lib/growth'
import MotionFigure from '@/components/yard/MotionFigure.vue'
import InnerPowerHistory from './InnerPowerHistory.vue'
import { useGrowthStore } from '@/stores/growth'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const growth = useGrowthStore()
const stage = computed(() => growth.stage)
const motion = computed(() => realmMotion(stage.value))
// 고른 외형과 그 외형의 동작. 성장 단계·익히는 동작 안내는 현재 경지를 그대로 쓴다.
const look = computed(() => growth.look)
const lookMotion = computed(() => realmMotion(look.value))
const looks = computed(() => REALMS.slice(0, stage.value.index + 1))
const savingLook = ref('')
const lookError = ref('')
const figure = ref(null)
// 동작 이름 말풍선을 누를 때마다 처음부터 다시 띄우기 위한 회차
const played = ref(0)
const historyOpen = ref(false)
const span = computed(
  () => (stage.value.next?.at ?? stage.value.power) - REALMS[stage.value.index].required,
)
const progress = computed(() => stage.value.power - REALMS[stage.value.index].required)

/**
 * 동작 재생
 * 1. 익히지 않았거나 이미 재생 중이면 무시
 * 2. 재생을 시작하면 동작 이름 표시
 */
async function play() {
  if (await figure.value?.play()) played.value += 1
}

/**
 * 외형 고르기
 * 1. 이미 고른 외형이거나 저장 중이면 무시
 * 2. 서버에 저장하고 초상·연무장·랭킹에 쓰는 외형 변경
 * 3. 실패하면 기존 외형을 유지하고 오류 문구 표시
 */
async function chooseLook(code) {
  if (savingLook.value || code === look.value.realm.code) return
  savingLook.value = code
  lookError.value = ''
  try {
    await growth.changeAppearance(code)
  } catch (cause) {
    lookError.value = errorMessage(cause, '외형을 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
  } finally {
    savingLook.value = ''
  }
}

// 외형이 바뀌면 이전 외형의 동작 이름을 남기지 않는다.
watch(
  () => look.value.realm.code,
  () => (played.value = 0),
)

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
        :disabled="!lookMotion.learned"
        :aria-label="
          lookMotion.learned
            ? `${lookMotion.name} 동작 보기`
            : `${lookMotion.label}가 되면 동작을 볼 수 있어요`
        "
        @click="play"
      >
        <span class="growth-aura" aria-hidden="true"></span>
        <MotionFigure
          ref="figure"
          :key="look.realm.code"
          :data-realm="look.realm.code"
          :still="realmImage(look.realm)"
          :idle="realmVideo(look.realm, 'idle')"
          :action="lookMotion.learned ? lookMotion.video : null"
        />
        <span v-if="played" :key="played" class="growth-motion-bubble">{{ lookMotion.name }}</span>
        <span class="growth-face-hint">{{
          lookMotion.learned ? '누르면 동작' : `${lookMotion.label}가 되면 동작`
        }}</span>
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
        <p class="growth-next">
          입문 {{ growth.summary.joinedDays }}일째 · 연속 수련 {{ growth.summary.streakDays }}일
        </p>
      </div>
    </section>

    <section class="growth-looks" aria-labelledby="growth-looks-title">
      <h3 id="growth-looks-title">외형 고르기</h3>
      <p class="side-note">
        {{
          looks.length > 1
            ? '지금까지 오른 경지의 외형을 고를 수 있어요. 랭킹에도 이 모습으로 나와요.'
            : '이류에 오르면 이전 경지의 외형도 고를 수 있어요.'
        }}
      </p>
      <ul>
        <li v-for="realm in looks" :key="realm.code">
          <button
            type="button"
            :data-look="realm.code"
            :aria-pressed="realm.code === look.realm.code"
            :disabled="Boolean(savingLook)"
            @click="chooseLook(realm.code)"
          >
            <img :src="realmImage(realm)" alt="" />
            <strong>{{ realm.name }}</strong>
            <small v-if="realm.code === stage.realm.code">현재 경지</small>
          </button>
        </li>
      </ul>
      <p v-if="lookError" class="hint" role="alert">{{ lookError }}</p>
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
        <li :class="{ locked: !motion.learned }">
          <span class="growth-motion-step">{{ motion.label }}</span>
          <strong>{{ motion.name }}</strong>
          <small v-if="motion.learned && look.realm.code !== stage.realm.code"
            >{{ stage.realm.name }} 외형에서 볼 수 있어요</small
          >
          <button v-else-if="motion.learned" class="side-text-button" type="button" @click="play">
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

    <section class="growth-history" aria-labelledby="growth-history-title">
      <div class="growth-history-head">
        <h3 id="growth-history-title">내공 획득 내역</h3>
        <button
          class="side-text-button"
          type="button"
          data-growth-history
          :aria-expanded="historyOpen"
          @click="historyOpen = !historyOpen"
        >
          {{ historyOpen ? '접기' : '펼치기' }}
        </button>
      </div>
      <InnerPowerHistory v-if="historyOpen" />
    </section>
  </div>
</template>

<style scoped>
.growth-history {
  grid-column: 1 / -1;
}
.growth-history-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
