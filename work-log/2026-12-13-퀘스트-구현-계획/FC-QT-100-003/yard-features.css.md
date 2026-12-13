# yard-features.css · FC-QT-100-003

[원본](../../../frontend/src/assets/styles/yard-features.css) · [작업 기록](../README.md)

주간 상태를 숨기지 않고 좁은 화면을 한 열로 바꾼다. 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```css
/* … 기존 구현 생략 */
  padding: 8px 2px;
  border-bottom: 1px solid var(--line);
}
.quest-list-weekly li { grid-template-columns: 14px minmax(0, 1fr) auto; padding-block: 5px; }
/* 수정 · 주간 상태를 숨기지 않고 좁은 화면을 한 열로 바꾼다 */
.quest-list-weekly .quest-state { grid-column: 3; justify-self: end; }
.quest-list-weekly .quest-body { grid-row: span 2; }
.quest-list-weekly .quest-mark { grid-row: span 2; }
@media (max-width: 700px) {
  .quest-list-weekly { grid-template-columns: minmax(0, 1fr); }
  .quest-layout .quest-list li { grid-template-columns: 12px minmax(0, 1fr) auto; gap: 4px 6px; }
  .quest-list .quest-body, .quest-list .quest-mark { grid-row: span 2; }
  .quest-list .quest-state, .quest-list .quest-claim { grid-column: 3; justify-self: end; }
}
.quest-list-weekly .quest-claim { grid-column: 3; }
.quest-list-weekly li .quest-body strong { font-size: 13px; }
.quest-mark { width: 10px; height: 10px; border: 1.5px solid #9e3c32; rotate: 45deg; justify-self: center; }
.done .quest-mark { background: #9e3c32; }
.quest-body { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 2px 8px; }
```
