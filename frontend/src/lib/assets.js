// 시안(PC 수련장 최종본 v3)의 그림·영상 파일을 한곳에서 불러와요.
// Vite가 빌드할 때 파일 이름에 해시를 붙이므로 화면에서는 이 주소만 써요.
import huashanMainGate from '@/assets/yard/huashan-main-gate.png'
import trainingYard from '@/assets/yard/training-yard.png'
import trainee from '@/assets/yard/trainee.png'
import cave from '@/assets/yard/focus/sasaengdo-v5.png'
import chamber from '@/assets/yard/focus/retreat-chamber.webp'
import waterfall from '@/assets/yard/focus/waterfall-grotto.webp'
import pavilion from '@/assets/yard/focus/huashan-pavilion.webp'
import morning from '@/assets/yard/focus/morning.webp'
import noon from '@/assets/yard/focus/noon.webp'
import sunset from '@/assets/yard/focus/sunset.webp'
import night from '@/assets/yard/focus/night.webp'
import afternoonLight from '@/assets/yard/focus/afternoon-light.webp'
import moonVeil from '@/assets/yard/focus/moon-veil.webp'
import morningBreeze from '@/assets/yard/focus/morning-breeze.mp4'
import noonBreeze from '@/assets/yard/focus/noon-breeze.mp4'
import sunsetBreeze from '@/assets/yard/focus/sunset-breeze.mp4'
import nightBreeze from '@/assets/yard/focus/night-breeze.mp4'
import homeDawn from '@/assets/yard/home/dawn.webp'
import homeDay from '@/assets/yard/home/day.webp'
import homeEvening from '@/assets/yard/home/evening.webp'
import homeNight from '@/assets/yard/home/night.webp'
import homeDawnFilm from '@/assets/yard/home/dawn.webm'
import homeDayFilm from '@/assets/yard/home/day.webm'
import homeEveningFilm from '@/assets/yard/home/evening.webm'
import homeNightFilm from '@/assets/yard/home/night.webm'
import recordVideoExample from '@/assets/yard/focus/record-video-example.mp4'

export const images = {
  huashanMainGate,
  trainingYard,
  trainee,
  morning,
  noon,
  sunset,
  night,
  afternoonLight,
  moonVeil,
}

export const films = {
  morning: morningBreeze,
  noon: noonBreeze,
  sunset: sunsetBreeze,
  night: nightBreeze,
}

// 연무장 홈 배경. 정지 그림(still)은 같은 영상(film)의 첫 장면
export const homeScenes = {
  dawn: { still: homeDawn, film: homeDawnFilm },
  day: { still: homeDay, film: homeDayFilm },
  evening: { still: homeEvening, film: homeEveningFilm },
  night: { still: homeNight, film: homeNightFilm },
}

// 폐관 수련 장소는 정지 풍경을, 운기 조식 장소는 하루 풍경(매화 처마)과 연무장을 써요.
export const staticPlaces = { cave, chamber, waterfall, pavilion }

export const placeImages = {
  plum: morning,
  yard: trainingYard,
  ...staticPlaces,
}

// 얼굴이 없는 책상 수련 장면 예시예요. 실제 타임랩스가 연결되기 전까지 재생·다운로드에 써요.
export { recordVideoExample }
