/**
 * 영웅담 (툰컷 형식 이야기)
 * - 한 장에 그림 칸(cut) 여러 개와 글을 함께 표시
 * - 장마다 열리는 경지와 세부 단계(requires)가 있으며 현재 단계 미만이면 잠김
 * - 그림은 수련장 풍경을 잘라 쓰는 시안 이미지, 정식 컷 이미지로 교체 예정
 * - {name}은 사용자 무호로 치환
 */
export const HERO_STORY = [
  {
    id: 'gate',
    chapter: '제1장 · 산문',
    title: '구름 위의 산문',
    requires: { realm: 'SAMRYU', tier: 'HASU' },
    cuts: [
      { image: 'huashanMainGate', position: '50% 38%', size: 'cover', wide: true },
      { image: 'huashanMainGate', position: '50% 82%', size: '210%', figure: true },
      { image: 'morning', position: '30% 40%', size: '180%' },
    ],
    narration: '운해를 헤치고 오른 끝에, 붉은 매화가 흩날리는 화산의 산문이 나타났다.',
    lines: [{ who: '{name}', text: '오늘부터 이곳에서 수련하겠습니다.' }],
  },
  {
    id: 'yard',
    chapter: '제1장 · 산문',
    title: '첫 연무장',
    requires: { realm: 'SAMRYU', tier: 'HASU' },
    cuts: [
      { image: 'trainingYard', position: '40% 60%', size: 'cover', wide: true, figure: true },
      { image: 'trainingYard', position: '12% 20%', size: '260%' },
      { image: 'noon', position: '60% 50%', size: '170%' },
    ],
    narration: '연무장에는 먼저 온 이들의 발자국이 깊게 패어 있었다.',
    lines: [
      { who: '사형', text: '검보다 먼저 앉는 법을 배워라. 엉덩이가 무거운 자가 끝까지 간다.' },
      { who: '{name}', text: '앉는 법이라니요?' },
    ],
  },
  {
    id: 'bow',
    chapter: '제2장 · 기초',
    title: '첫 포권',
    requires: { realm: 'SAMRYU', tier: 'HASU' },
    cuts: [
      { image: 'trainingYard', position: '38% 75%', size: '190%', wide: true, figure: true },
      { image: 'afternoonLight', position: '50% 50%', size: 'cover' },
      { image: 'trainingYard', position: '80% 30%', size: '230%' },
    ],
    narration: '하루 반 시진, 같은 자리에서 같은 동작을 되풀이했다.',
    lines: [{ who: '{name}', text: '내공이란 하루아침에 쌓이는 게 아니구나.' }],
  },
  {
    id: 'chamber',
    chapter: '제2장 · 기초',
    title: '폐관실의 등불',
    requires: { realm: 'SAMRYU', tier: 'JUNGSU' },
    cuts: [
      { image: 'chamber', position: '50% 50%', size: 'cover', wide: true },
      { image: 'chamber', position: '30% 60%', size: '200%', figure: true },
      { image: 'night', position: '50% 30%', size: '170%' },
    ],
    narration: '문을 닫자 바깥의 소리가 멀어졌다. 남은 것은 숨소리와 책장 넘기는 소리뿐.',
    lines: [{ who: '{name}', text: '한 장만 더. 오늘 정한 만큼은 채우고 나간다.' }],
  },
  {
    id: 'waterfall',
    chapter: '제3장 · 단련',
    title: '폭포 아래',
    requires: { realm: 'SAMRYU', tier: 'GOSU' },
    cuts: [
      { image: 'waterfall', position: '50% 40%', size: 'cover', wide: true },
      { image: 'waterfall', position: '60% 80%', size: '200%', figure: true },
      { image: 'moonVeil', position: '50% 50%', size: '160%' },
    ],
    narration: '쏟아지는 물줄기 아래에서도 마음은 흔들리지 않았다.',
    lines: [{ who: '사부', text: '이제야 검을 쥘 자격이 생겼구나.' }],
  },
  {
    id: 'promotion',
    chapter: '제3장 · 단련',
    title: '이류의 문턱',
    requires: { realm: 'IRYU', tier: 'HASU' },
    cuts: [
      { image: 'pavilion', position: '50% 50%', size: 'cover', wide: true },
      { image: 'pavilion', position: '40% 70%', size: '190%', figure: true },
      { image: 'sunset', position: '50% 40%', size: '170%' },
    ],
    narration: '운해정에 오르자 산 아래 세상이 한눈에 들어왔다.',
    lines: [{ who: '{name}', text: '여기까지 왔다. 하지만 아직 시작일 뿐이다.' }],
  },
  {
    id: 'cave',
    chapter: '제4장 · 사생동',
    title: '사생동의 시험',
    requires: { realm: 'ILRYU', tier: 'HASU' },
    cuts: [
      { image: 'cave', position: '50% 50%', size: 'cover', wide: true },
      { image: 'cave', position: '35% 60%', size: '210%', figure: true },
      { image: 'night', position: '70% 40%', size: '190%' },
    ],
    narration: '삶과 죽음을 가른다는 동굴. 그 끝에서 기다리는 것은 무엇인가.',
    lines: [{ who: '???', text: '여기까지 온 자는 오랜만이군.' }],
  },
]
