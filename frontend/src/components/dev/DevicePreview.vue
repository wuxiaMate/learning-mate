<script setup>
// 개발 서버 전용 기기별 화면 미리보기: 고른 기기 크기의 iframe에 현재 페이지를 띄움
// iframe 내부 뷰포트는 기기 크기 그대로 두고 바깥 표시 배율만 조정
import { computed, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { deviceGroups } from './devices'

const emit = defineEmits(['start'])
const picker = ref(null)
const stage = ref(null)
const frame = ref(null)
const group = ref('갤럭시')
const device = shallowRef(null)
const landscape = ref(false)
const source = ref('')
const available = ref({ width: 0, height: 0 })
const width = computed(() => (landscape.value ? device.value.height : device.value.width))
const height = computed(() => (landscape.value ? device.value.width : device.value.height))
const scale = computed(() =>
  Math.min(1, available.value.width / width.value, available.value.height / height.value),
)

const observer = new ResizeObserver(([entry]) => {
  available.value = entry.contentRect
})
watch(stage, (element) => {
  if (element) observer.observe(element)
})
onBeforeUnmount(() => observer.disconnect())

/**
 * 1. 기기 선택 창 닫기
 * 2. 첫 선택이면 현재 주소를 미리보기 원본으로 저장하고 앱 화면 숨김 요청
 * 3. 선택한 기기로 미리보기 크기 변경
 */
function selectDevice(item) {
  picker.value.hidePopover()
  if (!device.value) {
    source.value = window.location.href
    emit('start')
  }
  device.value = item
}

/**
 * 1. 미리보기 iframe의 현재 주소 확인
 * 2. 로그인·페이지 이동으로 주소가 바뀌었으면 그 주소로, 아니면 원본 주소로 복귀
 */
function exitPreview() {
  const url = frame.value.contentDocument?.URL
  window.location.replace(url && url !== 'about:blank' ? url : source.value)
}
</script>

<template>
  <div v-if="device" ref="stage" class="preview-stage">
    <iframe
      ref="frame"
      title="기기 미리보기"
      :src="source"
      :width="width"
      :height="height"
      :style="{ transform: `translate(-50%, -50%) scale(${scale})` }"
    ></iframe>
  </div>

  <div class="device-tools" :class="{ active: device }">
    <button type="button" popovertarget="device-picker" class="trigger" aria-label="기기 선택">
      <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
        <rect x="5" y="2" width="14" height="20" rx="3" />
        <path d="M10 5h4M11 19h2" />
      </svg>
      <span v-if="device" aria-live="polite">
        {{ device.name }}
        <small>{{ width }} × {{ height }} · {{ Math.round(scale * 100) }}%</small>
      </span>
      <span v-else>기기 선택</span>
      <svg width="14" height="14" viewBox="0 0 16 16" aria-hidden="true">
        <path d="m3 10 5-5 5 5" />
      </svg>
    </button>
    <template v-if="device">
      <button
        type="button"
        aria-label="화면 회전"
        title="화면 회전"
        @click="landscape = !landscape"
      >
        <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
          <path d="M3 11a9 9 0 1 1 2 7M3 5v6h6" />
        </svg>
      </button>
      <button type="button" aria-label="원래 화면으로" title="원래 화면으로" @click="exitPreview">
        <svg width="19" height="19" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m5 5 14 14M5 19 19 5" />
        </svg>
      </button>
    </template>
  </div>

  <section id="device-picker" ref="picker" popover aria-label="기기별 화면 크기">
    <header><strong>기기 선택</strong><small>세로 기준 · CSS px</small></header>
    <div class="groups">
      <button
        v-for="(_, label) in deviceGroups"
        :key="label"
        type="button"
        :aria-pressed="group === label"
        @click="group = label"
      >
        {{ label }}
      </button>
    </div>
    <button
      v-for="item in deviceGroups[group]"
      :key="item.name"
      type="button"
      class="device"
      :aria-pressed="device === item"
      @click="selectDevice(item)"
    >
      <span>{{ item.name }}</span>
      <small>{{ item.width }} × {{ item.height }}</small>
    </button>
    <footer v-if="!device">처음 선택하면 현재 페이지를 다시 불러옵니다.</footer>
  </section>
</template>

<style scoped>
.preview-stage {
  position: fixed;
  inset: 16px 16px 84px;
  overflow: hidden;
}
iframe {
  position: absolute;
  inset: 50% auto auto 50%;
  border: 0;
  outline: 1px solid var(--edge);
}
.device-tools,
#device-picker {
  position: fixed;
  inset: auto 20px 20px auto;
  margin: 0;
  color: var(--paper);
  border: 1px solid var(--edge);
  border-radius: 12px;
  background: #112832;
  box-shadow: 0 6px 24px #04111666;
  font:
    600 14px/1.45 'Malgun Gothic',
    sans-serif;
  font-variant-numeric: tabular-nums;
}
.device-tools {
  display: flex;
  padding: 4px;
}
button {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 40px;
  min-height: 40px;
  padding: 0 10px;
  border: 0;
  border-radius: 7px;
  background: transparent;
}
button:hover,
button[aria-pressed='true'] {
  background: #294852;
  color: #ffe6b5;
}
.trigger {
  gap: 8px;
  text-align: left;
}
svg {
  fill: none;
  stroke: var(--edge);
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}
#device-picker {
  bottom: 84px;
  width: min(328px, 100vw - 40px);
  max-height: calc(100dvh - 100px);
  padding: 14px;
  overscroll-behavior: contain;
}
header,
.device {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
}
header {
  padding: 2px 8px 12px;
  font-size: 17px;
}
small,
footer {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: #c1d1d4;
}
.groups {
  display: flex;
  margin-bottom: 6px;
  border-radius: 8px;
  background: #081b23;
}
.groups button {
  flex: 1;
}
.groups button[aria-pressed='true'] {
  background: var(--edge);
  color: #132831;
}
footer {
  margin-top: 6px;
  padding-top: 10px;
  border-top: 1px solid var(--line);
  text-align: center;
}
@media (max-width: 759px) {
  .device-tools:not(.active),
  .device-tools:not(.active) + #device-picker {
    display: none;
  }
  .device-tools,
  #device-picker {
    right: 8px;
    max-width: calc(100vw - 16px);
  }
}
</style>
