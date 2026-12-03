<script setup>
// 운기 조식의 하루 풍경(매화 처마)과 화산 연무장 풍경이에요. (시안 focus-landscape.js)
// 아침 → 한낮 → 노을 → 밤으로 바뀌고, 풍경 시간 설정에 따라 순환·실제 시각·집중 진행에 맞춰요.
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { films, images } from '@/lib/assets'

const props = defineProps({
  active: { type: Boolean, default: false },
  place: { type: String, default: 'plum' },
  skyTime: { type: String, default: 'cycle' },
  timezone: { type: String, default: 'Asia/Seoul' },
  progress: { type: Function, default: () => 0 },
})

const MINUTES_PER_DAY = 1440
const DAY_LENGTH_MS = 80000
const FIRST_MINUTE = 420

const root = ref(null)
const morning = ref(null)
const noon = ref(null)
const sunset = ref(null)
const night = ref(null)
const daylight = ref(null)
const moonVeil = ref(null)
const glint = ref(null)
const useYard = computed(() => props.place === 'yard')

const requestedFilms = new Set()
let mode = 'cycle'
let clock = new Intl.DateTimeFormat('en-GB', {
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
let lastClockRead = 0
let minutes = FIRST_MINUTE
let previousTimestamp
let lastPaintedMinute = -1
let animation

function filmElements() {
  return root.value ? [...root.value.querySelectorAll('video')] : []
}

function animating() {
  return props.active && !document.hidden && !useYard.value
}

function syncFilms() {
  for (const film of filmElements()) {
    if (animating() && !film.closest('[hidden]')) {
      if (requestedFilms.has(film)) continue
      requestedFilms.add(film)
      film.play().catch(() => {
        if (film.paused) film.classList.remove('has-footage')
      })
    } else if (requestedFilms.delete(film)) {
      film.pause()
      film.classList.remove('has-footage')
    }
  }
}

function smooth(value, start, end) {
  const fraction = Math.max(0, Math.min(1, (value - start) / (end - start)))
  return fraction * fraction * (3 - 2 * fraction)
}

function draw() {
  if (!daylight.value) return
  const hour = minutes / 60
  const nightOpacity = hour < 12 ? 1 - smooth(hour, 4.4, 7) : smooth(hour, 18, 21.2)
  const moon = hour < 12 ? 1 - smooth(hour, 4.2, 5.9) : smooth(hour, 19.65, 21.4)
  const noonOpacity = smooth(hour, 7, 12)
  const warmth = smooth(hour, 12.2, 18)
  const sunsetShare = smooth(hour, 16, 16.5)

  const day = daylight.value
  day.style.opacity = noonOpacity
  day.hidden = noonOpacity === 0 || nightOpacity === 1
  day.style.setProperty('--warmth', warmth)
  day.style.setProperty(
    '--daylight-grade',
    warmth === 0
      ? 'none'
      : `sepia(${0.24 * warmth}) saturate(${1 + 0.3 * warmth}) brightness(${1 - 0.08 * warmth})`,
  )
  day.style.setProperty('--afternoon-light', smooth(hour, 12.2, 16))
  sunset.value.style.setProperty('--edge', 114 * sunsetShare - 7 + '%')
  sunset.value.classList.toggle('crossing', sunsetShare > 0 && sunsetShare < 1)

  morning.value.hidden = noonOpacity === 1 || nightOpacity === 1
  noon.value.hidden = day.hidden || sunsetShare === 1
  sunset.value.hidden = day.hidden || sunsetShare === 0
  night.value.style.opacity = nightOpacity
  night.value.hidden = nightOpacity === 0
  moonVeil.value.style.opacity = 1 - moon
  glint.value.style.setProperty('--light-x', 54 + 42 * smooth(hour, 7, 18) + '%')
  glint.value.style.opacity =
    (1 - nightOpacity) * (0.2 + 0.55 * Math.sin(Math.PI * smooth(hour, 7, 18)))

  lastPaintedMinute = Math.floor(minutes)
  syncFilms()
}

function tick(timestamp) {
  if (mode === 'clock' && (lastClockRead === 0 || timestamp - lastClockRead >= 1000)) {
    const [hours, remainder] = clock.format(new Date()).split(':').map(Number)
    minutes = hours * 60 + remainder
    lastClockRead = timestamp
  } else if (mode === 'target') {
    minutes = (FIRST_MINUTE + props.progress() * MINUTES_PER_DAY) % MINUTES_PER_DAY
  } else if (mode === 'cycle' && previousTimestamp !== undefined) {
    minutes =
      (minutes + ((timestamp - previousTimestamp) * MINUTES_PER_DAY) / DAY_LENGTH_MS) %
      MINUTES_PER_DAY
  }
  previousTimestamp = timestamp
  if (Math.floor(minutes) !== lastPaintedMinute || (minutes >= 960 && minutes <= 990)) draw()
  animation = requestAnimationFrame(tick)
}

function syncAnimation() {
  cancelAnimationFrame(animation)
  previousTimestamp = undefined
  syncFilms()
  if (animating()) animation = requestAnimationFrame(tick)
}

function configure() {
  lastClockRead = 0
  mode = props.skyTime
  clock = new Intl.DateTimeFormat('en-GB', {
    timeZone: props.timezone,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  })
}

function onFilmPlaying(event) {
  if (requestedFilms.has(event.target)) event.target.classList.add('has-footage')
}

function onFilmError(event) {
  event.target.classList.remove('has-footage')
}

watch(
  () => [props.place, props.skyTime, props.timezone, props.progress],
  () => {
    configure()
    syncAnimation()
  },
)

watch(
  () => props.active,
  (active) => {
    configure()
    if (active) {
      minutes = FIRST_MINUTE
      draw()
    }
    syncAnimation()
  },
)

onMounted(() => {
  document.addEventListener('visibilitychange', syncAnimation)
  configure()
  if (props.active) {
    minutes = FIRST_MINUTE
    draw()
  }
  syncAnimation()
})

onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', syncAnimation)
  cancelAnimationFrame(animation)
  for (const film of filmElements()) film.pause()
  requestedFilms.clear()
})
</script>

<template>
  <div ref="root" class="focus-landscape breathing-landscape" aria-hidden="true" :hidden="!active">
    <img class="focus-yard-art" :src="images.trainingYard" alt="" :hidden="!useYard" />
    <div class="focus-plane" :hidden="useYard">
      <div ref="morning" class="focus-frame" data-sky="morning">
        <img class="focus-frame" :src="images.morning" alt="" />
        <video
          class="focus-frame"
          :src="films.morning"
          muted
          loop
          playsinline
          preload="none"
          @playing="onFilmPlaying"
          @error="onFilmError"
        ></video>
      </div>
      <div ref="daylight" class="focus-frame focus-daylight" hidden>
        <div class="focus-frame focus-daylight-grade">
          <div ref="noon" class="focus-frame" data-sky="noon" hidden>
            <img class="focus-frame" :src="images.noon" alt="" />
            <video
              class="focus-frame"
              :src="films.noon"
              muted
              loop
              playsinline
              preload="none"
              @playing="onFilmPlaying"
              @error="onFilmError"
            ></video>
            <img class="focus-frame focus-afternoon" :src="images.afternoonLight" alt="" />
          </div>
          <div ref="sunset" class="focus-frame focus-sunset" data-sky="sunset" hidden>
            <img class="focus-frame" :src="images.sunset" alt="" />
            <video
              class="focus-frame"
              :src="films.sunset"
              muted
              loop
              playsinline
              preload="none"
              @playing="onFilmPlaying"
              @error="onFilmError"
            ></video>
          </div>
        </div>
      </div>
      <div ref="night" class="focus-frame" data-sky="night" hidden>
        <img class="focus-frame" :src="images.night" alt="" />
        <video
          class="focus-frame"
          :src="films.night"
          muted
          loop
          playsinline
          preload="none"
          @playing="onFilmPlaying"
          @error="onFilmError"
        ></video>
        <img ref="moonVeil" class="focus-moon-veil" :src="images.moonVeil" alt="" />
      </div>
      <div ref="glint" class="focus-frame focus-glint"></div>
    </div>
  </div>
</template>
