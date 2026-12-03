<script setup>
// 화산 정문 배경과 오른쪽 로그인 기둥이에요. 로그인과 소셜 로그인 콜백(가입) 화면이 함께 써요.
import { images } from '@/lib/assets'

defineProps({
  title: { type: String, default: '화산에 들다' },
})
</script>

<template>
  <main class="gate-login" aria-labelledby="login-title">
    <div class="scene" aria-hidden="true">
      <img :src="images.huashanMainGate" alt="" />
    </div>
    <section class="login" aria-labelledby="login-title">
      <div class="brand"><span class="seal" aria-hidden="true">修</span>LearningMate</div>
      <h1 id="login-title">{{ title }}</h1>
      <slot />
    </section>
  </main>
</template>
