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
</template>
