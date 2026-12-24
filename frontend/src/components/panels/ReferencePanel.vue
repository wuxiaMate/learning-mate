<script setup>
// v0.4 화면 예시: 카메라 판정, 기록 저장, 수련방 연결 상태처럼 아직 실제로 연결되지 않은 동작을 보여 줘요.
// 예시 안의 버튼 가운데 연결된 것만 누를 수 있고, 나머지는 '(예시)'로 꺼 둬요.
import { computed, onMounted, ref } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { sideReferences } from '@/lib/references'
import { REFERENCE_ROUTES, useYardStore } from '@/stores/yard'

const props = defineProps(PANEL_PROPS)
const yard = useYardStore()

const LINKS = {
  14: { '카메라 권한 요청': '15', '다시 시도': '15', '수동 측정으로 시작': 'prepare' },
  15: { '다시 점검': '15', 'AI 수련 시작': '18' },
  18: { '몰입 보기': '22', 출관: 'record-history' },
  19: { 출관: 'record-history' },
  20: { '카메라 점검': '15', 출관: 'record-history' },
  21: { '몰입 보기': '22', 출관: 'record-history' },
  22: { '몰입 보기 종료': '18', 출관: 'record-history' },
  23: { '다시 저장': '24' },
  24: { '계획 완료 처리': '25', 수련장으로: 'close', '다음 계획 수련 준비': '25' },
  25: { 나중에: 'close', '카메라 확인 후 시작': 'camera-state' },
  32: { '공유 설정': '33', 보기: '33', '출관하고 내 기록 저장': 'record-history' },
  33: { '공유하지 않기': '32', '동의하고 공유': '32' },
  '04': { 나중에: 'close', '카메라 확인 후 이어하기': 'camera-state' },
}

const article = ref(null)
const route = props.name
const states = REFERENCE_ROUTES[route]
const id = states.includes(props.itemKey) ? props.itemKey : states[0]
const scene = sideReferences[id]
const recordParent = props.origin === 'record-search' ? 'record-search' : 'records'

const stateLinks = computed(() =>
  states.length > 1 ? states.map((state) => ({ state, label: sideReferences[state].label })) : [],
)

function openState(state) {
  yard.openPanel(route, { key: state, origin: props.origin })
}

// 버튼 이름에서 단축키 표시(<kbd>F</kbd>, Space, Esc)를 빼요.
// 시안은 글자 뒤에 공백이 있어야만 단축키를 지워서 '출관Esc'처럼 남아 연결이 꺼졌는데, 연결표의 뜻대로 이어요.
function actionLabel(action) {
  const copy = action.cloneNode(true)
  copy.querySelectorAll('kbd').forEach((key) => key.remove())
  return copy.textContent.trim().replace(/\s+(?:F|Space|Esc)$/, '')
}

// 예시 안의 버튼을 실제 이동과 이어 줘요.
onMounted(() => {
  const section = article.value
  for (const action of section.querySelectorAll('button')) {
    const label = actionLabel(action)
    const destination = LINKS[id]?.[label]
    if (destination === 'close') action.dataset.action = 'close'
    else if (destination) {
      if (/^\d+$/.test(destination)) {
        action.dataset.open = route
        action.dataset.key = destination
        if (props.origin) action.dataset.origin = props.origin
      } else action.dataset.open = destination
    } else {
      action.disabled = true
      action.setAttribute('aria-label', label + ' (예시)')
    }
  }
  if (id === '33') {
    const example = section.querySelector('.checkrow')
    const consent = document.createElement('label')
    consent.className = 'checkrow'
    const checkbox = document.createElement('input')
    checkbox.type = 'checkbox'
    consent.append(checkbox, example.textContent.replace('✓', '').trim())
    example.replaceWith(consent)
    const confirm = [...section.querySelectorAll('button')].find(
      (action) => action.textContent.trim() === '동의하고 공유',
    )
    confirm.disabled = true
    checkbox.addEventListener('change', () => {
      confirm.disabled = !checkbox.checked
    })
  }
})

function onArticleClick(event) {
  const button = event.target.closest('button')
  if (!button || button.disabled) return
  if (button.dataset.action === 'close') {
    yard.closePanel()
    return
  }
  if (button.dataset.open) {
    yard.openPanel(button.dataset.open, { key: button.dataset.key, origin: button.dataset.origin })
  }
}
</script>

<template>
  <p class="side-note reference-note">v0.4 화면 예시</p>
  <nav class="reference-states" aria-label="화면 상태">
    <button
      v-for="link in stateLinks"
      :key="link.state"
      class="side-text-button"
      type="button"
      :data-open="route"
      :data-key="link.state"
      :aria-current="id === link.state ? 'page' : null"
      @click="openState(link.state)"
    >
      {{ link.label }}
    </button>
    <button
      v-if="route === 'camera-state'"
      class="side-text-button"
      type="button"
      data-open="prepare"
      @click="yard.openPanel('prepare')"
    >
      폐관 준비로
    </button>
    <button
      v-if="route === 'record-history'"
      class="side-text-button"
      type="button"
      :data-open="recordParent"
      @click="yard.openPanel(recordParent, { origin: recordParent })"
    >
      {{ recordParent === 'record-search' ? '기록 찾기로' : '수련록으로' }}
    </button>
    <button
      v-if="route === 'together-reference'"
      class="side-text-button"
      type="button"
      data-open="together"
      @click="yard.openPanel('together')"
    >
      문파로
    </button>
  </nav>
  <!-- eslint-disable-next-line vue/no-v-html -- 시안에서 옮긴 고정 예시 마크업이에요. -->
  <article
    ref="article"
    class="reference-content"
    :data-scene="id"
    @click="onArticleClick"
    v-html="scene.markup"
  ></article>
</template>
