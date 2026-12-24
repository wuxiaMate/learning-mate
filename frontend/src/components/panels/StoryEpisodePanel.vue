<script setup>
import { computed } from 'vue'
import StoryEpisodeRow from './StoryEpisodeRow.vue'
import { findEpisode, isOpen } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useGrowthStore } from '@/stores/growth'
import { useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const yard = useYardStore()
const growth = useGrowthStore()
const episode = computed(() => findEpisode(props.itemKey))
const next = computed(() => findEpisode(episode.value.no + 1))

// 첫 화면에 바로 보이는 조각만 먼저 받고 나머지는 스크롤이 가까워지면 받는다.
const EAGER_SLICES = 2
</script>

<template>
  <article v-if="episode && isOpen(episode, growth.summary)" class="story-episode">
    <div class="story-progress" aria-hidden="true"></div>
    <img
      v-for="(slice, index) in episode.slices"
      :key="slice.src"
      :src="slice.src"
      :width="slice.width"
      :height="slice.height"
      :loading="index < EAGER_SLICES ? 'eager' : 'lazy'"
      :alt="index ? '' : `${episode.no}화 ${episode.title} 원고`"
    />
    <footer class="story-end">
      <p>{{ episode.no }}화 끝</p>
      <StoryEpisodeRow v-if="next" :episode="next" prefix="다음 화 · " />
      <button class="quiet-button" type="button" @click="yard.openPanel('story')">목록으로</button>
    </footer>
  </article>
</template>
