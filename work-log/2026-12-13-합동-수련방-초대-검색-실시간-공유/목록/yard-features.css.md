# yard-features.css

[원본 파일](../../../frontend/src/assets/styles/yard-features.css)

검색과 초대 입력란을 나란히 두고 작은 창에서 한 열로 바꾼다. 고정 공지가 긴 경우에도 방 너비를 유지한다. 영물과 영상을 자리 테두리 안에 배치하고 작은 책상 아이콘의 위치를 고정했다.

## 주요 구현

```css
/* 기존 구현 생략 */
.panel[data-panel='together-room'] { width: min(1200px, calc(100vw - 52px)); }
.panel[data-panel='together-notice'] { width: min(1000px, calc(100vw - 52px)); }
.room-list-view { display: grid; gap: 12px; }
.room-list-view .side-section-heading { align-items: center; }
/* 수정 */
.room-tools { display: grid; grid-template-columns: 1fr 1.2fr; gap: 12px; }
.room-tools form, .room-copy { display: flex; align-items: center; gap: 8px; min-width: 0; }
.room-tools input, .room-copy input { min-width: 0; flex: 1; border: 1px solid var(--line); background: #fffaf1; border-radius: 6px; padding: 8px 10px; font: inherit; color: var(--paper); }
.room-invite { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.room-invite p { margin: 0; color: var(--soft); font-size: 13px; }
.room-copy { flex: 1 1 260px; }
@media (max-width: 680px) { .room-tools { grid-template-columns: 1fr; } }
.room-list-view h3 small { color: var(--soft); font-size: 14px; font-weight: 400; }
.panel .room-create-button { min-height: 38px; padding: 4px 16px; font-size: 15px; }
.room-categories { display: flex; flex-wrap: wrap; gap: 6px; }
.room-categories button {
/* 기존 구현 생략 */
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border-radius: 6px;
}
/* 수정 */
.seat-avatar > .seat-camera { width: 100%; height: 100%; object-fit: cover; }
.seat-avatar > .seat-pet { width: 100%; height: 100%; object-fit: contain; }
.seat-pet.pet-gold { filter: sepia(.7) saturate(2.6) hue-rotate(-14deg) brightness(.98); }
.seat-pet.pet-ink { filter: brightness(.48) contrast(1.25) sepia(.25); }
.seat-desk { width: 64%; fill: none; stroke: #a7988a; stroke-width: 3.2; stroke-linecap: round; stroke-linejoin: round; }
/* 수정 */
.seat-avatar > :is(.seat-pet, .seat-camera) { position: absolute; inset: 0; display: block; }
.seat-clock, .seat-desk-badge {
  position: absolute;
  top: 6px;
  left: 6px;
  width: 22px;
/* 기존 구현 생략 */
  stroke: #7c6f63;
  stroke-width: 1.8;
  stroke-linecap: round;
}
/* 수정 */
.seat-desk-badge { stroke-width: 4; }
.seat-live {
  position: absolute;
  right: 5px;
  bottom: 5px;
/* 기존 구현 생략 */
  background: #9e3c32;
  color: #fff3df;
  font: 700 14px/1 var(--serif);
}
/* 수정 */
.room-pins { color: var(--paper); overflow-wrap: anywhere; }
.room-pins summary { color: #92392e; cursor: pointer; }
.room-view > p.room-notice-text { margin: 0; font-size: 13px; }
.room-view { grid-template-columns: minmax(0, 1fr); }
.room-notice-label { font-weight: 700; }
.room-notice-text { overflow: hidden; color: var(--soft); text-overflow: ellipsis; white-space: nowrap; }
.room-notice-bar > span:last-child { color: var(--gold); font-size: 22px; }
.room-status-line { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 6px 16px; }
/* 기존 구현 생략 */
}
```
