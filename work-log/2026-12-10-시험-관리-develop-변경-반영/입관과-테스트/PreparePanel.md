# PreparePanel.vue

[원본 파일](../../../frontend/src/components/panels/PreparePanel.vue)

입관 응답에서 받은 서버 세션의 UUID와 시작 시각을 사용하면서 계획에 연결된 시험 이름도 수련 스토어에 전달한다.

```html
<script setup>
import { clearSessionStart, prepareSessionStart, startFocusSession } from '@/api/sessions'
// ... 기존 구현 생략
async function submit() {
  // ... 입관 API 요청과 검증 생략
  // 수정: 서버 세션과 계획의 시험 이름을 함께 전달
    yard.startSession({
      name: session.title,
      ...linked,
      tag: plan?.tag,
      exam: plan?.exam,
      examName: journal.examName(plan?.exam, plan?.examName),
      planId: plan?.id,
      target: session.targetSeconds === null ? null : session.targetSeconds * 1000,
      environment: selected,
      sessionId: session.id,
      startedAt: Date.parse(session.startedAt),
    })
  // ... 기존 후처리 생략
}
</script>
```
