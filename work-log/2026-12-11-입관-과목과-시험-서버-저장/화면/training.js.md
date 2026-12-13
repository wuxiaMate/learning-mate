# training.js

[training.js](../../../frontend/src/stores/training.js)

training에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
      session.value = {
        sessionId: remote.id,
        name: remote.title,
        ...(remote.planId ? { planId: remote.planId } : {}),
        subjectId: remote.subjectId ?? null,
        exam: remote.examId ?? '',
        mode: 'camera-connected',
        target: remote.targetSeconds === null ? null : remote.targetSeconds * 1000,
        environment: { place: remote.placeCode.toLowerCase() },
        startedAt,
```
