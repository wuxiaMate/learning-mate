<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { images, staticPlaces } from '@/lib/assets'
import { REALMS, TIERS, tierPower } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
import { HERO_STORY } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useAuthStore } from '@/stores/auth'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const auth = useAuthStore()
const yard = useYardStore()
const nickname = computed(() => auth.user?.nickname || '청연')
const growth = useGrowthStore()
const stage = computed(() => growth.stage)
const pictures = { ...images, ...staticPlaces }
const opened = computed(
  () => HERO_STORY.filter((page) => growth.stage.power >= requirement(page.requires).power).length,
)
const index = ref(Math.max(0, opened.value - 1))
watch(opened, (count) => {
  index.value = Math.max(0, count - 1)
  closeLock()
})
const locked = ref(null)
const lockDialog = ref(null)
const lockTitle = useId()
const page = computed(() => HERO_STORY[index.value])

/**
 * 1. 이야기 속 이름 자리에 현재 회원 무호 대입
 */
function fill(text) {
  return text.replaceAll('{name}', nickname.value)
}

/**
 * 1. 장면별 배경 이미지와 위치·크기 조합
 */
function cutStyle(cut) {
  return {
    backgroundImage: `url(${pictures[cut.image]})`,
    backgroundPosition: cut.position,
    backgroundSize: cut.size,
  }
}

/**
 * 장 열림 조건
 * 1. 필요 경지·세부 단계 코드로 경지 순번과 단계 순번 조회
 * 2. 해당 단계에 필요한 누적 내공과 경지·단계 이름 반환
 */
function requirement({ realm, tier }) {
  const realmIndex = REALMS.findIndex(({ code }) => code === realm)
  const tierIndex = TIERS.findIndex(({ code }) => code === tier)
  return {
    power: tierPower(realmIndex, tierIndex),
    label: TIERS[tierIndex].name,
    realm: REALMS[realmIndex].name,
  }
}

/**
 * 장 넘기기
 * 1. 처음·끝을 벗어나면 무시
 * 2. 다음 장이 현재 단계보다 높으면 필요한 단계를 알리는 확인 창 표시
 * 3. 열린 장이면 해당 장으로 이동
 */
async function go(step) {
  const target = index.value + step
  if (target < 0 || target >= HERO_STORY.length) return
  if (target >= opened.value) {
    locked.value = { page: HERO_STORY[target], need: requirement(HERO_STORY[target].requires) }
    await nextTick()
    lockDialog.value?.showModal()
    return
  }
  index.value = target
}

/**
 * 1. 잠금 안내 창 닫기 및 대상 초기화
 */
function closeLock() {
  lockDialog.value?.close()
  locked.value = null
}

/**
 * 1. 잠금 안내 종료 후 수련 준비 화면 열기
 */
function train() {
  closeLock()
  yard.openPanel('prepare')
}
</script>

<template>
  <p v-if="!growth.summary" role="status">
    {{ growth.error ? '내공을 불러오지 못했어요.' : '내공 확인 중' }}
    <button v-if="growth.error" class="quiet-button" @click="growth.refresh">다시 시도</button>
  </p>
  <article v-else class="story-layout" :aria-label="`${page.chapter} ${page.title}`">
    <header class="story-heading">
      <p>{{ page.chapter }}</p>
      <h3>{{ page.title }}</h3>
      <span>{{ index + 1 }} / {{ HERO_STORY.length }}</span>
    </header>
    <div class="story-cuts">
      <figure
        v-for="(cut, position) in page.cuts"
        :key="page.id + position"
        class="story-cut"
        :class="{ wide: cut.wide }"
        :style="cutStyle(cut)"
      >
        <img v-if="cut.figure" class="story-figure" :src="images.trainee" alt="" />
        <figcaption v-if="position === 0" class="story-narration">{{ page.narration }}</figcaption>
        <p
          v-if="page.lines[position - 1]"
          class="story-bubble"
          :class="{ hero: page.lines[position - 1].who === '{name}' }"
        >
          <b>{{ fill(page.lines[position - 1].who) }}</b>
          {{ fill(page.lines[position - 1].text) }}
        </p>
      </figure>
    </div>
    <nav class="story-nav" aria-label="영웅담 장 넘기기">
      <button class="quiet-button" type="button" :disabled="index === 0" @click="go(-1)">
        ‹ 이전 장
      </button>
      <ol class="story-dots">
        <li
          v-for="(item, position) in HERO_STORY"
          :key="item.id"
          :class="{ current: position === index, locked: position >= opened }"
          :title="item.title"
        ></li>
      </ol>
      <button
        class="primary"
        type="button"
        data-story-next
        :disabled="index === HERO_STORY.length - 1"
        @click="go(1)"
      >
        다음 장 ›
      </button>
    </nav>
  </article>

  <Teleport to="body">
    <dialog
      v-if="locked"
      ref="lockDialog"
      class="panel story-lock-dialog"
      :aria-labelledby="lockTitle"
      @cancel.prevent="closeLock"
    >
      <div class="panel-fabric" aria-hidden="true"></div>
      <header class="panel-heading">
        <h2 :id="lockTitle">아직 펼칠 수 없는 장</h2>
      </header>
      <div class="panel-content">
        <p class="story-lock-title">「{{ locked.page.title }}」</p>
        <p>
          다음 장은 <strong>{{ locked.need.realm }} {{ locked.need.label }}</strong
          >에 올라야 열려요.
        </p>
        <p class="story-lock-progress">
          지금 {{ stage.realm.name }} {{ stage.label }} · 내공
          {{ (locked.need.power - stage.power).toLocaleString() }} 더 쌓기
        </p>
        <div class="schedule-actions">
          <button class="quiet-button" type="button" @click="closeLock">닫기</button>
          <button class="primary" type="button" @click="train">수련하러 가기</button>
        </div>
      </div>
    </dialog>
  </Teleport>
</template>
