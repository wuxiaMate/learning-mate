<script setup>
import { computed } from 'vue'
import { isOpen, unlockInfo } from '@/lib/heroStory'
import { useGrowthStore } from '@/stores/growth'
import { useYardStore } from '@/stores/yard'

const props = defineProps({
  episode: { type: Object, required: true },
  // 화 번호 앞에 붙이는 말 (예: 다음 화)
  prefix: { type: String, default: '' },
})
const yard = useYardStore()
const growth = useGrowthStore()
const open = computed(() => isOpen(props.episode, growth.summary))
const unlock = computed(() => unlockInfo(props.episode, growth.summary))
</script>

<template>
  <button
    class="story-row"
    type="button"
    :disabled="!open"
    :data-episode="episode.no"
    @click="yard.openPanel('story-episode', { key: episode.no })"
  >
    <span class="story-thumb">
      <img v-if="open" :src="episode.thumbnail" alt="" />
      <svg v-else viewBox="0 0 24 24" role="img" aria-label="잠김">
        <rect x="5" y="11" width="14" height="9" rx="1.5" />
        <path d="M8 11V8a4 4 0 0 1 8 0v3" />
      </svg>
    </span>
    <span class="story-name">
      <small>{{ prefix }}{{ episode.no }}화</small>
      <strong>{{ episode.title }}</strong>
    </span>
    <span class="story-unlock">
      <span v-for="line in unlock" :key="line">{{ line }}</span>
    </span>
  </button>
</template>
