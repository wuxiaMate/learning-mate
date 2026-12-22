<script setup>
import { ref } from 'vue'
import { useYardStore } from '@/stores/yard'
import schedule from '@/assets/icons/hwasan/schedule.webp'
import record from '@/assets/icons/hwasan/record.webp'
import stats from '@/assets/icons/hwasan/stats.webp'
import training from '@/assets/icons/hwasan/training.webp'
import quest from '@/assets/icons/hwasan/quest.webp'
import ranking from '@/assets/icons/hwasan/ranking.webp'
import story from '@/assets/icons/hwasan/story.webp'

const yard = useYardStore()
const nav = ref(null)
const menu = [
  ['planner', '계획', schedule],
  ['library', '자료실', record],
  ['stats', '통계', stats],
  ['training', '수련', training],
  ['quests', '퀘스트', quest],
  ['ranking', '랭킹', ranking],
  ['story', '영웅담', story],
]
function isCurrent(id) {
  if (!yard.panel.open) return false
  const name = yard.panel.name
  if (['training', 'prepare', 'breathing'].includes(name)) return id === 'training'
  if (['taxonomy', 'schedule'].includes(yard.navCurrent)) return id === 'planner'
  if (['records', 'record-search'].includes(yard.navCurrent)) return id === 'library'
  return id === yard.navCurrent
}
function move(event) {
  const buttons = [...nav.value.querySelectorAll('button')]
  const i = buttons.indexOf(event.target)
  const n = buttons.length
  const key = { Home: 0, End: n - 1, ArrowLeft: (i + n - 1) % n, ArrowRight: (i + 1) % n }[
    event.key
  ]
  if (key === undefined) return
  event.preventDefault()
  buttons[key].focus()
}
defineExpose({
  focusTraining: () =>
    nav.value?.querySelector('[data-open="training"]')?.focus({ preventScroll: true }),
  currentEntry: () => nav.value?.querySelector('[aria-current="page"]'),
})
</script>

<template>
  <nav ref="nav" class="yard-navigation" aria-label="연무장 메뉴" @keydown="move">
    <button
      v-for="[id, label, icon] in menu"
      :key="id"
      type="button"
      :data-open="id"
      :aria-current="isCurrent(id) ? 'page' : undefined"
      :aria-expanded="
        id === 'training' ? yard.panel.open && yard.panel.name === 'training' : undefined
      "
      @click="yard.openPanel(id)"
    >
      <span><img :src="icon" alt="" /></span>{{ label }}
    </button>
  </nav>
</template>
