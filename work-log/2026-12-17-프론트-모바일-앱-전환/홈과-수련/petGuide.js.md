# 영물의 사용 안내

[원본 frontend/src/lib/petGuide.js](../../../frontend/src/lib/petGuide.js) · [작업 기록](../README.md)

## 역할과 변경 내용

일정과 수련 시작, 에이전트, 기록과 수련방 안내를 새 버튼 위치에 맞췄다.

## 핵심 코드

```javascript
// 수정 · 영물의 사용 안내
export const PET_NAME = '소백'

export const PET_GREETING = '무엇이 궁금하신가요? 일정, 폐관 수련, 퀘스트처럼 물어봐 주세요.'

const GUIDES = [
  {
    keys: ['일정', '계획', '스케줄'],
    text: '하단 일정에서 계획 추가를 누르세요. 주간표의 빈칸을 눌러도 돼요.',
    open: 'schedule',
    label: '수련 일정 열기',
  },
  {
    keys: ['커리큘럼', '에이전트', '추천', '자료'],
    text: '일정의 학습 에이전트가 한 주 커리큘럼과 자료를 골라 드려요.',
    open: 'study-agent',
    label: '학습 에이전트 열기',
  },
  {
    keys: ['폐관', '시작', '공부', '집중', '카메라'],
    text: '아래 가운데 수련에서 폐관 수련을 선택한 뒤 카메라와 목표 시간을 설정하세요.',
    open: 'prepare',
    label: '폐관 수련 준비',
  },
  // ... 기존 구현 생략
]
```
