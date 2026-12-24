// 시안(PC 수련장 최종본 v3)의 그림·영상 파일을 한곳에서 불러와요.
// Vite가 빌드할 때 파일 이름에 해시를 붙이므로 화면에서는 이 주소만 써요.
import huashanMainGate from '@/assets/yard/huashan-main-gate.png'
import loginPoster from '@/assets/yard/login-poster.webp'
import trainingYard from '@/assets/yard/training-yard.png'
import chamber from '@/assets/yard/focus/retreat-chamber.webp'
import waterfall from '@/assets/yard/focus/waterfall-grotto.webp'
import pavilion from '@/assets/yard/focus/huashan-pavilion.webp'
import caveDrip from '@/assets/yard/focus/cave/drip.webp'
import caveDripFilm from '@/assets/yard/focus/cave/drip.webm'
import caveDripPicture from '@/assets/yard/focus/cave/drip-motion.webp'
import plumDawn from '@/assets/yard/focus/plum/dawn.webp'
import plumDay from '@/assets/yard/focus/plum/day.webp'
import plumEvening from '@/assets/yard/focus/plum/evening.webp'
import plumNight from '@/assets/yard/focus/plum/night.webp'
import plumDawnFilm from '@/assets/yard/focus/plum/dawn.webm'
import plumDawnPicture from '@/assets/yard/focus/plum/dawn-motion.webp'
import plumDayFilm from '@/assets/yard/focus/plum/day.webm'
import plumDayPicture from '@/assets/yard/focus/plum/day-motion.webp'
import plumEveningFilm from '@/assets/yard/focus/plum/evening.webm'
import plumEveningPicture from '@/assets/yard/focus/plum/evening-motion.webp'
import plumNightFilm from '@/assets/yard/focus/plum/night.webm'
import plumNightPicture from '@/assets/yard/focus/plum/night-motion.webp'
import homeDawn from '@/assets/yard/home/dawn.webp'
import homeDay from '@/assets/yard/home/day.webp'
import homeEvening from '@/assets/yard/home/evening.webp'
import homeNight from '@/assets/yard/home/night.webp'
import homeDawnFilm from '@/assets/yard/home/dawn.webm'
import homeDawnPicture from '@/assets/yard/home/dawn-motion.webp'
import homeDayFilm from '@/assets/yard/home/day.webm'
import homeDayPicture from '@/assets/yard/home/day-motion.webp'
import homeEveningFilm from '@/assets/yard/home/evening.webm'
import homeEveningPicture from '@/assets/yard/home/evening-motion.webp'
import homeNightFilm from '@/assets/yard/home/night.webm'
import homeNightPicture from '@/assets/yard/home/night-motion.webp'
import recordVideoExample from '@/assets/yard/focus/record-video-example.mp4'

export const images = { huashanMainGate, loginPoster }

// 연무장 홈 배경. 정지 그림(still)은 같은 영상(film)의 첫 장면, 움직이는 그림(picture)은 영상이 막힐 때 사용
export const homeScenes = {
  dawn: { still: homeDawn, film: homeDawnFilm, picture: homeDawnPicture },
  day: { still: homeDay, film: homeDayFilm, picture: homeDayPicture },
  evening: { still: homeEvening, film: homeEveningFilm, picture: homeEveningPicture },
  night: { still: homeNight, film: homeNightFilm, picture: homeNightPicture },
}

// 운기 조식의 매화나무 아래 풍경. 시간대 구분은 홈 배경과 동일
export const plumScenes = {
  dawn: { still: plumDawn, film: plumDawnFilm, picture: plumDawnPicture },
  day: { still: plumDay, film: plumDayFilm, picture: plumDayPicture },
  evening: { still: plumEvening, film: plumEveningFilm, picture: plumEveningPicture },
  night: { still: plumNight, film: plumNightFilm, picture: plumNightPicture },
}

// 폐관 수련의 물방울 떨어지는 동굴 풍경
export const caveScene = { still: caveDrip, film: caveDripFilm, picture: caveDripPicture }

// 수련 장소 선택 그림과 영상이 없는 장소의 풍경
export const placeImages = {
  chamber,
  waterfall,
  pavilion,
  plum: plumDay,
  cave: caveDrip,
  yard: trainingYard,
}

// 얼굴이 없는 책상 수련 장면 예시예요. 실제 타임랩스가 연결되기 전까지 재생·다운로드에 써요.
export { recordVideoExample }
