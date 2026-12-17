# 스타일 적용 순서

[원본 frontend/src/assets/styles/index.css](../../../frontend/src/assets/styles/index.css) · [작업 기록](../README.md)

## 역할과 변경 내용

공통·기능 스타일 뒤에 모바일 규칙을 불러온다.

## 핵심 코드

```css
/* 수정 · 스타일 적용 순서 */
/* 공통 스타일을 먼저 불러오고 앱 화면 크기에 맞춘 규칙을 마지막에 적용한다. */
@import './training-yard.css';
@import './side-references.css';
@import './side-tabs.css';
/* 가입 약관 동의·정책 페이지 (시안 밖 추가 화면) */
@import './gate-terms.css';
@import './yard-features.css';

@import './mobile.css';
```
