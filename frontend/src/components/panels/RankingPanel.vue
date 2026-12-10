<script setup>
// 화산파 랭킹: 누적 내공·이번 주 내공 순위, 상위 3인 단상, 4위부터 목록과 내 순위 주변
import { computed, ref } from 'vue'
import { images } from '@/lib/assets'
import { PANEL_PROPS } from '@/lib/panel'
import { RANKINGS, SECT_MEMBERS, SECT_NAME, topPercent } from '@/lib/ranking'

defineProps(PANEL_PROPS)
const tab = ref('total')
const PODIUM_ORDER = [1, 0, 2]

const board = computed(() => RANKINGS[tab.value])
const podium = computed(() => PODIUM_ORDER.map((index) => board.value.rows[index]))
const rest = computed(() => board.value.rows.slice(3))
const mine = computed(() => board.value.rows.find((row) => row.me))
const updatedAt = (() => {
  const now = new Date()
  const day = '일월화수목금토'[now.getDay()]
  return `${now.getMonth() + 1}.${now.getDate()} (${day}) ${String(now.getHours()).padStart(2, '0')}:00`
})()

function change(row) {
  if (!row.change) return { mark: '–', label: '변동 없음', kind: 'same' }
  const up = row.change > 0
  return {
    mark: (up ? '▲' : '▼') + Math.abs(row.change),
    label: `${Math.abs(row.change)}계단 ${up ? '오름' : '내림'}`,
    kind: up ? 'up' : 'down',
  }
}
</script>

<template>
  <div class="ranking-layout side-data">
    <div class="feature-tabs" role="tablist" aria-label="랭킹 종류">
      <button
        v-for="(item, key) in RANKINGS"
        :id="`ranking-${key}-tab`"
        :key="key"
        class="side-text-button"
        type="button"
        role="tab"
        :aria-selected="tab === key"
        @click="tab = key"
      >
        {{ item.label }}
      </button>
      <p class="ranking-updated">
        문하생 {{ SECT_MEMBERS }}명 · {{ updatedAt }} 기준 · 매시 정각 갱신
      </p>
    </div>

    <section class="ranking-mine" aria-label="내 순위">
      <p>
        <small>{{ SECT_NAME }} 안 내 순위</small>
        <strong data-ranking-mine>{{ mine.rank }}위</strong>
        <span>상위 {{ topPercent(mine.rank) }}%</span>
      </p>
      <dl>
        <div>
          <dt>{{ board.unit }}</dt>
          <dd>{{ mine.score.toLocaleString() }}</dd>
        </div>
        <div>
          <dt>경지</dt>
          <dd>{{ mine.realm }} {{ mine.stage }}단계</dd>
        </div>
        <div>
          <dt>지난 집계보다</dt>
          <dd :class="`rank-${change(mine).kind}`">{{ change(mine).mark }}</dd>
        </div>
      </dl>
    </section>

    <ol class="ranking-podium" aria-label="상위 3인">
      <li v-for="row in podium" :key="row.rank" :class="`podium-${row.rank}`">
        <span class="podium-figure"><img :src="images.trainee" alt="" /></span>
        <span class="podium-rank">{{ row.rank }}</span>
        <strong>{{ row.nickname }}</strong>
        <small>{{ row.realm }} {{ row.stage }}단계</small>
        <span class="podium-score">{{ row.score.toLocaleString() }}</span>
      </li>
    </ol>

    <table class="ranking-table">
      <thead>
        <tr>
          <th scope="col">순위</th>
          <th scope="col">무호</th>
          <th scope="col">경지</th>
          <th scope="col">{{ board.unit }}</th>
          <th scope="col">이번 주 순공</th>
        </tr>
      </thead>
      <tbody>
        <template v-for="row in rest" :key="row.rank">
          <tr v-if="row.gap" class="ranking-gap" aria-hidden="true">
            <td colspan="5">⋮</td>
          </tr>
          <tr :class="{ 'ranking-me': row.me }" :data-ranking-row="row.rank">
            <td>
              <span class="ranking-rank">{{ row.rank }}</span>
              <small :class="`rank-${change(row).kind}`" :aria-label="change(row).label">{{
                change(row).mark
              }}</small>
            </td>
            <th scope="row">{{ row.nickname }}<small v-if="row.me"> (나)</small></th>
            <td>{{ row.realm }} {{ row.stage }}</td>
            <td>
              <span class="ranking-bar"
                ><span :style="{ width: (row.score / board.rows[0].score) * 100 + '%' }"></span
              ></span>
              <b>{{ row.score.toLocaleString() }}</b>
            </td>
            <td>{{ row.weekHours }}시간</td>
          </tr>
        </template>
      </tbody>
    </table>
    <p class="hint">
      내공은 폐관 수련·운기 조식·퀘스트 보상으로 쌓여요. 이번 주 순위는 월요일 0시에 새로 집계해요.
    </p>
  </div>
</template>
