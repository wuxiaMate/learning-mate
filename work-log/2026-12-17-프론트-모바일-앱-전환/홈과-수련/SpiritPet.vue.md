# 영물 길잡이

[원본 frontend/src/components/yard/SpiritPet.vue](../../../frontend/src/components/yard/SpiritPet.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

영물 이미지를 PNG로 연결하고 질문 입력과 기존 바로가기를 유지한다.

## 핵심 코드

```vue
<!-- 수정 · 영물 길잡이 -->
<script setup>
// 연무장 무인 옆의 영물(소백). 누르면 질문 입력창만 열리고, 답은 영물 위 말풍선으로 보여요.
import { nextTick, ref } from 'vue'
import spiritFox from '@/assets/yard/spirit-fox.png'
import { PET_GREETING, PET_NAME, petReply } from '@/lib/petGuide'
import { useYardStore } from '@/stores/yard'

const yard = useYardStore()
const open = ref(false)
const question = ref('')
const reply = ref(null)
const input = ref(null)
const hopping = ref(0)
// ... 기존 구현 생략
</script>

<template>
<!-- ... 기존 구현 생략 -->
    <button
      class="pet-body"
      type="button"
      data-spirit-pet
      :aria-expanded="String(open)"
      :aria-label="`${PET_NAME}에게 묻기`"
      @click="toggle"
    >
      <img :key="hopping" :src="spiritFox" alt="" />
      <span class="pet-name">{{ PET_NAME }}</span>
    </button>
<!-- ... 기존 구현 생략 -->
</template>
```
