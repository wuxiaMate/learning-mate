# GrowthPanel.vue

[원본 파일](../../../frontend/src/components/panels/GrowthPanel.vue)

현재 경지로 동작을 재생하고 다음 경지는 실루엣으로 표시한다. 생사경에서는 기존 조건에 따라 미리보기를 숨긴다.

```vue
<script setup>
// 수정 - 성장 정보와 경지 이미지 연결
import { REALMS, TIERS, realmImage, realmMotions } from '@/lib/growth'
// ... 기존 구현 생략
const stage = computed(() => growth.stage)
// ... 기존 구현 생략
</script>
<template>
  <!-- 수정 - 경지에 맞는 이미지 표시 -->
<img
          :key="playing?.run ?? 0"
          :data-realm="stage.realm.code"
          :src="realmImage(stage.realm)"
          alt=""
          :class="playing ? `motion-${playing.kind}` : 'motion-idle'"
        />
<!-- 기존 구현 생략 -->
<section v-if="stage.nextRealm" class="growth-silhouette" aria-labelledby="growth-next-title">
      <h3 id="growth-next-title">다음 경지의 모습</h3>
      <div class="growth-silhouette-card">
        <!-- 다음 경지의 실제 외곽선을 보여 주고 색상은 기존 필터로 가린다. -->
        <img :src="realmImage(stage.nextRealm)" alt="" />
        <span aria-hidden="true">?</span>
      </div>
      <p>
        <strong>{{ stage.nextRealm.name }}</strong>
        <small>내공 {{ stage.nextRealm.required.toLocaleString() }}에 외관 변화</small>
      </p>
      <button class="quiet-button" type="button" @click="yard.openPanel('story')">
        영웅담 보기
      </button>
    </section>
</template>
```
