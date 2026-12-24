<script setup>
import { ref } from 'vue'

defineProps({ label: { type: String, required: true } })
const period = defineModel('period', { type: String, required: true })
const hour = defineModel('hour', { type: String, required: true })
const minute = defineModel('minute', { type: String, required: true })
const periodInput = ref(null)

defineExpose({ focus: () => periodInput.value?.focus() })
</script>

<template>
  <fieldset class="schedule-field schedule-time-field">
    <legend>{{ label }}</legend>
    <div class="schedule-time-parts">
      <select ref="periodInput" v-model="period" :aria-label="`${label} 오전·오후`">
        <option value="am">오전</option>
        <option value="pm">오후</option>
      </select>
      <label>
        <input
          v-model="hour"
          type="text"
          inputmode="numeric"
          pattern="0?[1-9]|1[0-2]"
          maxlength="2"
          :aria-label="`${label} 시`"
          required
          @focus="$event.target.select()"
        />
        <span aria-hidden="true">시</span>
      </label>
      <label>
        <input
          v-model="minute"
          type="text"
          inputmode="numeric"
          pattern="[0-5]?[0-9]"
          maxlength="2"
          :aria-label="`${label} 분`"
          required
          @focus="$event.target.select()"
        />
        <span aria-hidden="true">분</span>
      </label>
    </div>
  </fieldset>
</template>

<style scoped>
.schedule-time-field {
  padding: 0;
  margin: 0;
  border: 0;
}

.schedule-time-field legend {
  margin-block-end: 4px;
  padding: 0;
}

.schedule-time-parts {
  display: grid;
  grid-template-columns: 1.15fr repeat(2, minmax(0, 1fr));
  gap: 6px;
}

.schedule-time-parts label {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 4px;
}

.schedule-time-parts input {
  padding-inline: 4px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}
</style>
