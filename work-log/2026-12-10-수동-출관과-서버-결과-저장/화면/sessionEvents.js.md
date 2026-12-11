# sessionEvents.js

출관 결과를 받은 세션의 전송 대기열을 비워요. [원본 파일](../../../frontend/src/api/sessionEvents.js)

```javascript
// 추가 또는 수정
  function discard(key) {
    save(key, [])
  }

  return { add, flush, discard }
// … 기존 구현 생략
```
