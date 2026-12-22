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
import caveDrip from '@/assets/yard/focus/cave/drip.webp'
import caveDripFilm from '@/assets/yard/focus/cave/drip.webm'
import plumDawn from '@/assets/yard/focus/plum/dawn.webp'
import plumDay from '@/assets/yard/focus/plum/day.webp'
import plumEvening from '@/assets/yard/focus/plum/evening.webp'
import plumNight from '@/assets/yard/focus/plum/night.webp'
import plumDawnFilm from '@/assets/yard/focus/plum/dawn.webm'
import plumDayFilm from '@/assets/yard/focus/plum/day.webm'
import plumEveningFilm from '@/assets/yard/focus/plum/evening.webm'
import plumNightFilm from '@/assets/yard/focus/plum/night.webm'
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

// 연무장 홈 배경. 정지 그림(still)은 같은 영상(film)의 첫 장면
export const homeScenes = {
  dawn: { still: homeDawn, film: homeDawnFilm },
  day: { still: homeDay, film: homeDayFilm },
  evening: { still: homeEvening, film: homeEveningFilm },
  night: { still: homeNight, film: homeNightFilm },
}

// 운기 조식의 매화나무 아래 풍경. 시간대 구분은 홈 배경과 동일
export const plumScenes = {
  dawn: { still: plumDawn, film: plumDawnFilm },
  day: { still: plumDay, film: plumDayFilm },
  evening: { still: plumEvening, film: plumEveningFilm },
  night: { still: plumNight, film: plumNightFilm },
}

// 폐관 수련의 물방울 떨어지는 동굴 풍경
export const caveScene = { still: caveDrip, film: caveDripFilm }

// 영웅담 장면에 쓰는 정지 풍경
export const staticPlaces = { cave, chamber, waterfall, pavilion }

// 수련 장소 선택 그림과 영상이 없는 장소의 풍경
export const placeImages = {
  ...staticPlaces,
  plum: plumDay,
  cave: caveDrip,
  yard: trainingYard,
}

// 얼굴이 없는 책상 수련 장면 예시예요. 실제 타임랩스가 연결되기 전까지 재생·다운로드에 써요.
export { recordVideoExample }
