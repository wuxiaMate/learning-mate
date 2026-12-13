# RecordTimeline.vue

[RecordTimeline.vue](../../../frontend/src/components/panels/RecordTimeline.vue)

RecordTimeline에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
<script setup>
// 한 회차에서 실제 이벤트가 저장된 구간을 집중·일시정지 띠로 그려요.
import { computed } from 'vue'
import { formatDuration } from '@/lib/dates'
import { STATE_LABELS } from '@/lib/records'

const props = defineProps({
  events: { type: Array, required: true },
  serverSegments: { type: Array, default: undefined },
})

const segments = computed(() => {
  if (props.serverSegments) {
    return props.serverSegments.filter(({ seconds }) => seconds > 0).map(({ state, seconds }) => ({
      duration: seconds * 1000,
      state,
      name: STATE_LABELS[state],
      label: STATE_LABELS[state] + ' ' + formatDuration(seconds * 1000),
    }))
  }
  const list = []
  for (const [index, event] of props.events.slice(0, -1).entries()) {
    if (event.label === '목표 달성') break
    const duration = props.events[index + 1].time - event.time
```

```vue
    const paused = event.label.includes('일시정지')
    const name = paused ? '일시정지' : '집중'
    list.push({
      duration,
      state: paused ? 'PAUSED' : 'FOCUS',
      name,
      label: name + ' ' + (duration < 1000 ? '1초 미만' : formatDuration(duration)),
    })
  }
```

```vue
    >
      <span
        v-for="(segment, index) in segments"
        :key="index"
        :class="{
          'record-segment-paused': segment.state === 'PAUSED',
          'record-segment-focused': segment.state === 'FOCUS',
          'record-segment-away': segment.state === 'AWAY',
          'record-segment-unknown': segment.state === 'UNKNOWN',
        }"
        :style="{ flexGrow: segment.duration }"
        :title="segment.label"
      ></span>
    </div>
```

```vue
      }}</span>
    </div>
  </div>
</template>

<style scoped>
.record-segment-away { background: #ba6457; }
.record-segment-unknown { background: #88817b; }
</style>
```
