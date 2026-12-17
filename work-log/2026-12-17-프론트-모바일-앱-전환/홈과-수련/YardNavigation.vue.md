# 하단 메뉴

[원본 frontend/src/components/yard/YardNavigation.vue](../../../frontend/src/components/yard/YardNavigation.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

버튼 일곱 개에 PNG와 패널 이름을 연결한다. 키보드 화살표와 Home, End도 지원한다.

## 핵심 코드

```vue
<!-- 수정 · 하단 메뉴 -->
<script setup>
import { ref } from 'vue'
import { useYardStore } from '@/stores/yard'
import calendar from '@/assets/icons/calendar.png'
import journal from '@/assets/icons/closed_book.png'
import chart from '@/assets/icons/bar_chart.png'
import swords from '@/assets/icons/crossed_swords.png'
import scroll from '@/assets/icons/scroll.png'
import trophy from '@/assets/icons/trophy.png'
import book from '@/assets/icons/open_book.png'

const yard = useYardStore()
const nav = ref(null)
const menu = [
  ['schedule', '일정', calendar],
  ['records', '기록', journal],
  ['stats', '통계', chart],
  ['training', '수련', swords],
  ['quests', '퀘스트', scroll],
  ['ranking', '랭킹', trophy],
  ['story', '영웅담', book],
]
function isCurrent(id) {
  if (!yard.panel.open) return false
  const name = yard.panel.name
  if (['training', 'prepare', 'breathing'].includes(name)) return id === 'training'
  if (['taxonomy', 'schedule'].includes(yard.navCurrent)) return id === 'schedule'
  if (yard.navCurrent === 'record-search') return id === 'records'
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
```
