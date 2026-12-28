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
  <div v-if="!previewing" class="app-frame"><RouterView /></div>
  <DevicePreview v-if="DevicePreview" @start="previewing = true" />
  <small v-if="devServerVersion" class="dev-server-version">{{ devServerVersion }}</small>
</template>

<style scoped>
.dev-server-version {
  position: fixed;
  top: env(safe-area-inset-top);
  left: 50%;
  z-index: 9999;
  padding: 1px 6px;
  border-radius: 0 0 6px 6px;
  background: rgb(0 0 0 / 55%);
  color: #fff;
  font: 10px/1.4 monospace;
  transform: translateX(-50%);
  pointer-events: none;
}
</style>
