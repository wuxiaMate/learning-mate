<script setup>
// 약관 본문 표시 (제목·문단·목록)
// - headingLevel: 본문 제목 태그 단계, 화면 제목 바로 아래 단계로 지정
import { computed } from 'vue'
import { parseTerms } from '@/lib/termsText'

const props = defineProps({
  content: { type: String, required: true },
  headingLevel: { type: Number, default: 3 },
})

const blocks = computed(() => parseTerms(props.content))
const headingTag = computed(() => `h${props.headingLevel}`)
</script>

<template>
  <div class="terms-document">
    <template v-for="(block, index) in blocks" :key="index">
      <component :is="headingTag" v-if="block.type === 'heading'">{{ block.text }}</component>
      <ul v-else-if="block.type === 'list'">
        <li v-for="(item, itemIndex) in block.items" :key="itemIndex">{{ item }}</li>
      </ul>
      <p v-else>{{ block.text }}</p>
    </template>
  </div>
</template>
