<script setup>
// 왼쪽 세로 탐색: 처음에는 접혀 있고, 가장자리 화살표로 열어요.
// 수련·기록·통계는 한 묶음씩 펼치고, 문파와 설정은 바로 열어요.
import { computed, nextTick, ref } from 'vue'
import { NAV_GROUPS, NAV_LINKS, useYardStore } from '@/stores/yard'

const yard = useYardStore()
const nav = ref(null)
const toggle = ref(null)

const label = computed(() => (yard.navOpen ? '수련 기능 접기' : '수련 기능 펼치기'))

function visibleControls() {
  if (!nav.value) return []
  return [...nav.value.querySelectorAll('summary, button')].filter((control) => {
    const group = control.closest('.yard-side-group')
    return control.matches('summary') || !group || group.open
  })
}

/** 탐색을 열고 닫아요. 열면 현재 화면 항목이나 펼친 묶음에 초점을 둬요. */
async function setOpen(open, moveFocus = true) {
  yard.setNavOpen(open)
  if (!moveFocus) return
  await nextTick()
  if (!open) {
    toggle.value?.focus()
    return
  }
  const visible = visibleControls()
  const active = nav.value.querySelector('[aria-current="page"]')
  const target =
    (active && visible.includes(active) ? active : null) ||
    nav.value.querySelector('details[open] > summary') ||
    visible[0]
  target?.focus()
}

function onToggle(group, event) {
  if (event.target.open) yard.navGroup = group.id
  else if (yard.navGroup === group.id) yard.navGroup = null
}

function onSummaryClick(group, event) {
  // details의 기본 열고 닫기 대신 상태로 다뤄서 한 묶음만 펼쳐 둬요.
  event.preventDefault()
  yard.navGroup = yard.navGroup === group.id ? null : group.id
}

function onKeydown(event) {
  const visible = visibleControls()
  const index = visible.indexOf(event.target)
  if (index < 0) return
  if (event.key === 'Escape') {
    event.preventDefault()
    setOpen(false)
    return
  }
  const directions = {
    ArrowUp: (index + visible.length - 1) % visible.length,
    ArrowDown: (index + 1) % visible.length,
    Home: 0,
    End: visible.length - 1,
  }
  if (!(event.key in directions)) return
  event.preventDefault()
  visible[directions[event.key]].focus()
}

defineExpose({ setOpen, currentEntry: () => nav.value?.querySelector('[aria-current="page"]') })
</script>

<template>
  <div class="yard-navigation">
    <button
      ref="toggle"
      class="side-toggle"
      type="button"
      aria-controls="yard-side"
      :aria-expanded="String(yard.navOpen)"
      :aria-label="label"
      :title="label"
      @click="setOpen(!yard.navOpen)"
    ></button>
    <nav
      id="yard-side"
      ref="nav"
      class="yard-side"
      aria-label="수련 기능"
      :hidden="!yard.navOpen"
      @keydown="onKeydown"
    >
      <details
        v-for="group in NAV_GROUPS"
        :key="group.id"
        class="yard-side-group"
        name="yard-section"
        :open="yard.navGroup === group.id"
        @toggle="onToggle(group, $event)"
      >
        <summary @click="onSummaryClick(group, $event)">{{ group.label }}</summary>
        <div>
          <button
            v-for="item in group.items"
            :key="item.open"
            type="button"
            :data-open="item.open"
            :aria-current="yard.navCurrent === item.open ? 'page' : null"
            @click="yard.openPanel(item.open)"
          >
            <span aria-hidden="true">{{ item.icon }}</span
            >{{ item.label }}
          </button>
        </div>
      </details>
      <button
        v-for="item in NAV_LINKS"
        :key="item.open"
        type="button"
        :data-open="item.open"
        :aria-current="yard.navCurrent === item.open ? 'page' : null"
        @click="yard.openPanel(item.open)"
      >
        <span aria-hidden="true">{{ item.icon }}</span
        >{{ item.label }}
      </button>
    </nav>
  </div>
</template>
