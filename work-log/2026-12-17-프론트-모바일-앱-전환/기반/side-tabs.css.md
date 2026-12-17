# 기능 탭과 일정표의 좁은 화면 대응

[원본 frontend/src/assets/styles/side-tabs.css](../../../frontend/src/assets/styles/side-tabs.css) · [작업 기록](../README.md)

## 역할과 변경 내용

PC 측면 탐색을 제거하고 주간표와 날짜 목록을 컨테이너 폭 기준 한 열로 배치한다.

## 핵심 코드

```css
/* 수정 · 기능 탭과 일정표의 좁은 화면 대응 */
@container (max-width: 450px) {
  .journal-week-layout { grid-template-columns: minmax(0, 1fr); gap: 14px; }
  .journal-daily { padding-inline-start: 0; }
}
```
