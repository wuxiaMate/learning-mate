<script setup>
// 화산 정문 배경과 오른쪽 로그인 기둥이에요. 로그인과 소셜 로그인 콜백(가입) 화면이 함께 써요.
// - poster: 로그인 화면 전용. 풍경과 상호 대신 하얀 배경에 제목 글씨와 주인공 그림 표시
// - 아래쪽 정책 링크: 로그인 전 화면 어디서나 약관·개인정보 처리방침 열람
// - 새 탭으로 열기 → 가입 중 입력·체크 상태 유지
import { RouterLink } from 'vue-router'
import { images } from '@/lib/assets'

defineProps({
  title: { type: String, default: '화산에 들다' },
  poster: { type: Boolean, default: false },
})
</script>

<template>
  <main class="gate-login" :class="{ poster }" aria-labelledby="login-title">
    <img v-if="poster" class="poster-art" :src="images.loginPoster" alt="" />
    <div v-else class="scene" aria-hidden="true">
      <img :src="images.huashanMainGate" alt="" />
    </div>
    <section class="login" aria-labelledby="login-title">
      <div v-if="!poster" class="brand">
        <span class="seal" aria-hidden="true">修</span>LearningMate
      </div>
      <h1 id="login-title" :class="{ 'sr-only': poster }">{{ title }}</h1>
      <slot />
      <nav class="gate-policies" aria-label="정책 문서">
        <RouterLink :to="{ name: 'policy', params: { doc: 'terms' } }" target="_blank">
          이용약관
        </RouterLink>
        <RouterLink :to="{ name: 'policy', params: { doc: 'privacy' } }" target="_blank">
          <strong>개인정보 처리방침</strong>
        </RouterLink>
      </nav>
    </section>
  </main>
</template>
