# PreparePanel.vue

수련 이름·시험·계획 선택을 보존하고, 서버 계획 ID와 기기 정보를 입관 요청에 넣는다. [원본 파일](../../../frontend/src/components/panels/PreparePanel.vue)

```vue
<!-- 수정 -->
<script setup>
// 폐관 수련·운기 조식 준비: 보상 안내 → 수련 환경(카메라, 장소, 배경음, 과목, 집중 시간) → 카메라 배치 안내
// 카메라가 연결되어야 다음 단계로 넘어가고 수련을 시작할 수 있어요. (시안 training-setup.js)
import { computed, nextTick, onBeforeUnmount, reactive, ref, shallowRef } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
async function submit() {
  if (starting.value) return
  if (step.value > 0 && !hasLiveCamera()) {
    cameraTick.value += 1
    return
  }
  if (step.value < STEPS.length - 1) {
    showStep(step.value + 1)
    return
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
    const name = form.name.trim() || defaultName
    const selectedPlan = plan.value
    const request = prepareSessionStart(owner, {
      title: name,
      kind: breathing ? 'BREATHING' : 'SECLUSION',
      targetSeconds: duration === null ? null : duration * 60,
      placeCode: selected.place.toUpperCase(),
      ...(selectedPlan?.startsAt ? { planId: selectedPlan.id } : {}),
    })
<!-- … 기존 구현 생략 -->

<!-- 수정 -->
    yard.startSession({
      name: session.title,
      ...linked,
      tag: selectedPlan?.tag,
      exam: form.exam,
      examName: journal.examName(
        form.exam,
        linkedExam.value?.id === form.exam ? linkedExam.value.name : undefined,
      ),
      planId: session.planId ?? selectedPlan?.id,
      target: session.targetSeconds === null ? null : session.targetSeconds * 1000,
      environment: selected,
      sessionId: session.id,
      startedAt: Date.parse(session.startedAt),
<!-- … 기존 구현 생략 -->
```
