# PreparePanel.vue

[PreparePanel.vue](../../../frontend/src/components/panels/PreparePanel.vue)

PreparePanel에서 입관 과목과 시험 서버 저장을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
      title: name,
      kind: sessionKind,
      targetSeconds: duration === null ? null : duration * 60,
      placeCode: selected.place.toUpperCase(),
      subjectId: linked.subjectId,
      examId: form.exam || null,
      ...(selectedPlan?.startsAt ? { planId: selectedPlan.id } : {}),
    })

    let session
    try {
      session = await startFocusSession(request)
    } catch (cause) {
      if ([400, 404, 409].includes(cause.response?.status)) clearSessionStart(owner, request)
      if (active && errorCode(cause) === 'SESSION_ALREADY_ACTIVE' && (await yard.checkTraining()))
        return
      throw cause
    }
```
