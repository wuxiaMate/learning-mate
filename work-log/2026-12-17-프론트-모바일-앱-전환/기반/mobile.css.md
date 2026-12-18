# 세로형 앱의 화면 배치

[원본 frontend/src/assets/styles/mobile.css](../../../frontend/src/assets/styles/mobile.css) · [작업 기록](../README.md)

## 역할과 변경 내용

최대 폭과 동적 높이, 안전 영역, 가로 모드, 메뉴 터치 영역, 수련 타이머와 패널별 레이아웃을 정의한다.

## 핵심 코드

```css
/* 추가 · 세로형 앱의 화면 배치 */
/* 휴대폰과 데스크톱에서 같은 화면과 대화상자 폭을 사용한다. */
:root {
  --app-width: min(100%, 450px);
  --safe-top: env(safe-area-inset-top, 0px);
  --safe-bottom: env(safe-area-inset-bottom, 0px);
  --hud: linear-gradient(110deg, #132831fa, #213d41fa 55%, #112934fc);
  --edge: #e4bf83;
}
html,
body {
  min-height: 100%;
  background: #13242e;
}
#app {
  display: flex;
  justify-content: center;
  min-height: 100dvh;
  background: radial-gradient(ellipse at center, #344956, #12222c);
}
.app-frame {
  position: relative;
  isolation: isolate;
  width: var(--app-width);
  background: #183236;
  box-shadow: 0 7px 25px #030e1470;
  container-type: inline-size;
}
/* ... 기존 구현 생략 */
.yard {
  position: relative;
  isolation: isolate;
  height: 100dvh;
  min-height: 280px;
  container-type: size;
  overflow: hidden;
}
/* ... 기존 구현 생략 */
@container (width < 360px) {
  .yard-navigation {
    grid-template-columns: repeat(3, 1fr) 1.2fr repeat(3, 1fr);
    padding-inline: 0;
  }
  .yard-navigation [data-open='training'] span {
    width: 15cqw;
  }
}
```
