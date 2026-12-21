import './assets/styles/index.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import client, { onUnauthorized } from './api/client'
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

// 열린 화면에서도 필수 약관 시행 후 첫 API 응답을 받으면 재동의로 이동한다.
client.interceptors.response.use(undefined, (error) => {
  if (
    error.response?.data?.error?.code === 'RECONSENT_REQUIRED' &&
    router.currentRoute.value.name === 'yard'
  ) {
    router.replace({ name: 'account-terms' })
  }
  return Promise.reject(error)
})

app.mount('#app')
