# 모든 라우트의 공통 폭

[원본 frontend/src/App.vue](../../../frontend/src/App.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

RouterView를 단일 컨테이너로 감싸 인증과 연무장에 같은 폭을 적용했다.

## 핵심 코드

```vue
<!-- 수정 · 모든 라우트의 공통 폭 -->
<template>
  <div class="app-frame"><RouterView /></div>
</template>
```
