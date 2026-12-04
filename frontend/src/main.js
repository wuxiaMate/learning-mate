import './assets/styles/index.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { onUnauthorized } from './api/client'
import { useAuthStore } from './stores/auth'

const app = createApp(App)

app.use(createPinia())
app.use(router)

// 사용 중 세션이 만료돼 API가 401이면 사용자 정보를 비우고 로그인 화면으로
onUnauthorized(() => {
  useAuthStore().user = null
  if (router.currentRoute.value.name !== 'login') {
    router.replace({ name: 'login', query: { reason: 'login-required' } })
  }
})

app.mount('#app')
