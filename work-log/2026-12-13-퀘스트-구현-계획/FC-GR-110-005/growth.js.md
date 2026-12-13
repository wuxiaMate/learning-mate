# growth.js · FC-GR-110-005

[원본](../../../frontend/src/lib/growth.js) · [작업 기록](../README.md)

더 이상 쓰지 않는 예시 잔액을 제거한다. 회원의 실제 경지에 따라 영웅담 열람 범위 갱신에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// … 기존 구현 생략
export function realmMotions(stage, index = stage.index) {
  return REALMS[index].motions.map((name, position) => {
    const step = position + 1
// … 기존 구현 생략
      kind: MOTION_KINDS[position],
      learned: index < stage.index || (index === stage.index && stage.step >= step),
    }
  })
// 수정 · 더 이상 쓰지 않는 예시 잔액을 제거한다
}
```
