<script setup>
import { defineAsyncComponent, ref, watch } from 'vue'
import { keepAppPresence } from '@/lib/appPresence'
import { useAuthStore } from '@/stores/auth'

// 미리보기 안과 자동화 테스트에서는 앱만 실행하고, 배포 빌드에는 도구를 포함하지 않는다.
const DevicePreview =
  import.meta.env.DEV && window.self === window.top && !navigator.webdriver
    ? defineAsyncComponent(() => import('./components/dev/DevicePreview.vue'))
    : null
const previewing = ref(false)
// 개발 서버(tools/dev-server)에서만 지금 떠 있는 커밋 번호를 표시한다.
const devServerVersion = import.meta.env.VITE_DEV_SERVER_VERSION

// 로그인한 동안에는 어느 화면에 있어도 앱 접속 상태를 유지한다.
const auth = useAuthStore()
watch(
  () => auth.user?.id,
  (userId, _, onCleanup) => {
    if (userId) onCleanup(keepAppPresence())
  },
  { immediate: true },
)
</script>

<template>
  <div v-if="!previewing" class="app-frame">
    <RouterView />
    <small v-if="devServerVersion" class="dev-server-version">{{ devServerVersion }}</small>
  </div>
  <DevicePreview v-if="DevicePreview" @start="previewing = true" />
</template>

<style scoped>
/*
 * 아이폰은 화면 위쪽에 고정(fixed)된 요소가 있으면 상태 표시줄 둘레를 흐리게 만들 수 있어 아래에 absolute로 둔다.
 * 둥근 모서리와 가운데 홈 막대, 아래 메뉴 글자를 피한 자리다.
 */
.dev-server-version {
  position: absolute;
  bottom: calc(1px + env(safe-area-inset-bottom, 0px) * 0.15);
  left: 22px;
  z-index: 1;
  padding: 0 2px;
  border-radius: 4px;
  background: rgb(0 0 0 / 55%);
  color: #fff;
  font: 8px/1.3 monospace;
  pointer-events: none;
}
</style>
