<script setup>
// 수련으로 경지가 올랐을 때 결과 화면 위에 보여 주는 축하 연출
import { computed } from 'vue'
import { REALMS, realmImage } from '@/lib/growth'

const props = defineProps({
  // 보상 응답의 promotion: { realm, realmName }
  promotion: { type: Object, required: true },
})
const realm = computed(() => REALMS.find(({ code }) => code === props.promotion.realm))
</script>

<template>
  <section class="realm-promotion" role="status" :data-realm-promotion="promotion.realm">
    <img v-if="realm" :src="realmImage(realm)" alt="" />
    <p>
      <small>경지 상승</small>
      <strong>{{ promotion.realmName }}에 올랐어요</strong>
    </p>
  </section>
</template>

<style scoped>
.realm-promotion {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin: 0 0 14px;
  padding: 10px 16px;
  border: 1.5px solid #9e3c32;
  border-radius: 10px;
  background: radial-gradient(circle at 30% 50%, #fff3d2, #f3dcc0 70%);
  animation: promotion-rise 0.9s ease-out both;
}
.realm-promotion img {
  width: 92px;
  height: 92px;
  object-fit: contain;
  animation: promotion-glow 1.6s ease-out both;
}
.realm-promotion p {
  display: grid;
  margin: 0;
}
.realm-promotion small {
  color: #7a5a3c;
}
.realm-promotion strong {
  color: #9e3c32;
  font: 700 22px/1.4 var(--serif);
}
@keyframes promotion-rise {
  from {
    opacity: 0;
    translate: 0 14px;
  }
}
@keyframes promotion-glow {
  0% {
    filter: brightness(3) blur(6px);
    scale: 0.8;
  }
  60% {
    filter: brightness(1.4);
    scale: 1.08;
  }
}
@media (prefers-reduced-motion: reduce) {
  .realm-promotion,
  .realm-promotion img {
    animation: none;
  }
}
</style>
