# 화면 초기 배율과 안전 영역

[원본 frontend/index.html](../../../frontend/index.html) · [작업 기록](../README.md)

## 역할과 변경 내용

노치가 있는 화면과 가상 키보드에 맞춰 뷰포트를 설정하고 PNG 파비콘을 연결했다.

## 핵심 코드

```html
<!-- 수정 · 화면 초기 배율과 안전 영역 -->
<!doctype html>
<html lang="ko">
  <head>
    <meta charset="UTF-8" />
    <link rel="icon" type="image/png" href="/src/assets/icons/cherry_blossom.png" />
    <meta
      name="viewport"
      content="width=device-width, initial-scale=1, viewport-fit=cover, interactive-widget=resizes-content"
    />
    <meta name="color-scheme" content="light dark" />
    <title>화산문파 수련장 | LearningMate</title>
  </head>
  <body>
    <div id="app"></div>
    <script type="module" src="/src/main.js"></script>
  </body>
</html>
```
