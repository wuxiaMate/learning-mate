# YardView.vue

[원본 파일](../../../frontend/src/views/YardView.vue)

성장 정보가 도착하면 중앙 무인을 표시한다. 퀘스트 보상으로 승급하면 초상과 동시에 바뀐다. 경지 코드를 전달해 키와 발 위치를 맞춘다.

```vue
<script setup>
// 수정 - 성장 정보와 경지 이미지 연결
import { realmImage } from '@/lib/growth'
import { useGrowthStore } from '@/stores/growth'
// ... 기존 구현 생략
const growth = useGrowthStore()
// ... 기존 구현 생략
</script>
<template>
  <!-- 수정 - 경지에 맞는 이미지 표시 -->
<img
        v-if="growth.summary"
        class="hero"
        :data-realm="growth.stage.realm.code"
        :src="realmImage(growth.stage.realm)"
        alt=""
      />
</template>
```
