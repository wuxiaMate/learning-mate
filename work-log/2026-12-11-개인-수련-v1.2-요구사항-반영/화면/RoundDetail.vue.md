# RoundDetail.vue

집중률과 목표를 넘겨 수련한 시간을 표시한다. [원본 파일](../../../frontend/src/components/panels/RoundDetail.vue)

```vue
<!-- 수정 -->
  return [
    record.subject || `과목 없음 (${FREE_TRAINING})`,
    record.tag,
    journal.examName(record.exam, record.examName) || (record.exam && '이전에 연결한 시험'),
    record.mode === 'camera'
      ? 'AI 카메라'
      : record.mode === 'camera-connected'
        ? '카메라 연결'
        : record.mode === 'manual'
          ? '직접 재기'
          : '',
  ].filter(Boolean)
})

const metrics = computed(() => {

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
  return [
    ...(goals ? [['계획 순공', formatDuration(record.target)]] : []),
    ['실제 순공', formatDuration(record.duration)],
    ...(goals ? [['달성률', Math.floor((record.duration * 100) / record.target) + '%']] : []),
    ...(Number.isFinite(record.focusRate) ? [['집중률', record.focusRate + '%']] : []),
    ...(goals && record.duration > record.target
      ? [['넘친 시간', formatDuration(record.duration - record.target)]]
      : []),
    ['수련 내공', reward],
  ]
})
```
