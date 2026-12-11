# training-yard.css

몰입 보기에서 화면 중앙에 순공 타이머를 크게 표시한다. [원본 파일](../../../frontend/src/assets/styles/training-yard.css)

```css
/* 수정 */
.schedule-actions { justify-content: end; }
.schedule-actions [data-action="ask-delete-plan"] { margin-right: auto; }
.schedule-conflict, .schedule-delete { padding-top: 6px; border-top: 1px solid var(--line); }
.schedule-conflict p, .schedule-delete p { margin: 0 auto 0 0; color: #873a2e; }

.timer-view .session-bar {
  position: fixed;
  inset: 0;
  display: grid;
  place-content: center;
  margin: 0;
  text-align: center;
  background: rgb(22 29 24 / 88%);
  z-index: 4;
}

.timer-view #elapsed {
  font-size: clamp(3rem, 16vw, 9rem);
  font-variant-numeric: tabular-nums;
}
```
