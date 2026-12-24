<script setup>
import StoryEpisodeRow from './StoryEpisodeRow.vue'
import { EPISODES, STORY_TITLE } from '@/lib/heroStory'
import { PANEL_PROPS } from '@/lib/panel'
import { useGrowthStore } from '@/stores/growth'

defineProps(PANEL_PROPS)
const growth = useGrowthStore()
</script>

<template>
  <p v-if="!growth.summary" role="status">
    {{ growth.error ? '내공을 불러오지 못했어요.' : '내공 확인 중' }}
    <button v-if="growth.error" class="quiet-button" @click="growth.refresh">다시 시도</button>
  </p>
  <section v-else class="story-list" :aria-label="STORY_TITLE">
    <header>
      <h3>{{ STORY_TITLE }}</h3>
      <p>수련으로 내공을 쌓으면 다음 화가 열려요.</p>
    </header>
    <ol>
      <li v-for="episode in EPISODES" :key="episode.no">
        <StoryEpisodeRow :episode="episode" />
      </li>
    </ol>
  </section>
</template>
