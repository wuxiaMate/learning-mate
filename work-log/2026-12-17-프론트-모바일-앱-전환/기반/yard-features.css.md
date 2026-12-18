# 절기 현황판과 수련방 좌석

[원본 frontend/src/assets/styles/yard-features.css](../../../frontend/src/assets/styles/yard-features.css) · [작업 기록](../README.md)

## 역할과 변경 내용

장식이 화면을 넘어가지 않도록 현황판 안에 배치하고 책과 시계 PNG의 위치를 조정한다.

## 핵심 코드

```css
/* 수정 · 절기 현황판과 수련방 좌석 */
.yard-plan-board.solar-term-day {
  position: relative;
  border-color: #b3271c;
  background: linear-gradient(130deg, #fff0d5, #fff9ee 75%);
  box-shadow: inset 0 0 12px rgb(194 64 46 / 14%);
}
.yard-plan-board.solar-term-day .status-today-values strong { color: #8e1f16; }
.yard-plan-board.solar-term-day .status-progress-line progress::-webkit-progress-value {
  background: linear-gradient(90deg, #9f1d14, #e0452f, #ff8a5b);
}
.solar-term-seal {
  position: absolute;
  top: -7px;
  left: 8px;
  padding: 3px 8px;
  border-radius: 4px;
  background: #b3271c;
  color: #fff3dc;
  font: 700 12px/1 var(--serif);
  pointer-events: none;
}
```
