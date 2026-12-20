# CharacterStatus.vue

[원본 파일](../../../frontend/src/components/yard/CharacterStatus.vue)

조회 전에는 빈 초상 자리를 유지한다. 경지 코드를 스타일에 전달해 삼류 얼굴의 잘림을 방지한다.

```vue
<script setup>
// 수정 - 성장 정보와 경지 이미지 연결
import { realmImage } from '@/lib/growth'
// ... 기존 구현 생략
const stage = computed(() => growth.stage)
// ... 기존 구현 생략
</script>
<template>
  <!-- 수정 - 경지에 맞는 이미지 표시 -->
<span class="yard-portrait" :data-realm="stage.realm.code" aria-hidden="true">
      <img v-if="growth.summary" :src="realmImage(stage.realm)" alt="" />
    </span>
</template>
```
