# package.json · 테스트 라이브러리 버전 범위

원본 파일은 [frontend/package.json](../../../frontend/package.json)에서 확인할 수 있다.

## 역할과 변경 내용

Vue 컴포넌트 테스트에 쓰는 `@vue/test-utils`의 버전 범위가 `^2.6.0`에서 `^2.4.11`로 변경됐다.

## 핵심 코드

```diff
"devDependencies": {
   "@playwright/test": "^1.65.2",
-  "@vue/test-utils": "^2.6.0",
+  "@vue/test-utils": "^2.4.11",
   "eslint": "^10.10.0",
```
