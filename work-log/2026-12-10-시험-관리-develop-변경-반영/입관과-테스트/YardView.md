# YardView.vue

[원본 파일](../../../frontend/src/views/YardView.vue)

진행 중 수련 조회 중에 시작 버튼을 비활성화하지 않아, 패널을 닫으면 폐관 수련이나 운기 조식을 열었던 버튼으로 초점을 돌릴 수 있다.

```html
<template>
  <!-- 수정: 조회 중에도 패널을 연 버튼의 초점을 유지 -->
      <div class="training-actions" :hidden="training.sceneActive">
        <button
          ref="prepareButton"
          class="primary enter-button"
          type="button"
          data-open="prepare"
          @click="yard.openPanel('prepare')"
        >
          <span class="diamond" aria-hidden="true"></span>
          폐관 수련
        </button>
        <button
          class="quiet-button enter-button"
          type="button"
          data-open="breathing"
          @click="yard.openPanel('breathing')"
        >
          운기 조식
        </button>
      </div>
  <!-- ... 기존 화면 생략 -->
</template>
```
