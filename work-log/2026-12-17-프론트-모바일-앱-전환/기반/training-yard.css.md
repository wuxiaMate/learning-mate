# 수련 배경과 타이머

[원본 frontend/src/assets/styles/training-yard.css](../../../frontend/src/assets/styles/training-yard.css) · [작업 기록](../README.md)

## 역할과 변경 내용

전체 창에 고정하던 연무장 배치와 중복 메뉴를 걷어내고 시간 글자 크기를 앱 폭에 맞춘다.

## 핵심 코드

```css
/* 수정 · 수련 배경과 타이머 */
.gate-login .scene {
  position: absolute;
  z-index: -1;
  inset: 0;
  overflow: hidden;
}

/* ... 기존 구현 생략 */
.timer-view #elapsed {
  font-size: clamp(3rem, 16cqw, 5rem);
  font-variant-numeric: tabular-nums;
}
```
