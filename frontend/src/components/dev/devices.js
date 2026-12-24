// 세로 방향, 브라우저 도구 모음을 제외한 전체 화면 기준 CSS px.
// Android 화면 확대 설정에 따라 달라질 수 있다. 출처와 선정 기준은 작업 기록 참고.
export const deviceGroups = {
  갤럭시: [
    { name: '갤럭시 S26', width: 360, height: 780 },
    { name: '갤럭시 S26 Ultra', width: 412, height: 891 },
    { name: '갤럭시 S25', width: 360, height: 780 },
    { name: '갤럭시 S25 Ultra', width: 412, height: 891 },
    { name: '갤럭시 S24 Ultra', width: 384, height: 832 },
    { name: '갤럭시 A16', width: 384, height: 832 },
    { name: '갤럭시 Z 플립6 · 펼침', width: 360, height: 880 },
    { name: '갤럭시 Z 폴드5 · 커버', width: 344, height: 882 },
  ],
  아이폰: [
    { name: '아이폰 17 Pro Max', width: 440, height: 956 },
    { name: '아이폰 17', width: 402, height: 874 },
    { name: '아이폰 16', width: 393, height: 852 },
    { name: '아이폰 15 Pro Max', width: 430, height: 932 },
    { name: '아이폰 13', width: 390, height: 844 },
    { name: '아이폰 SE 3세대', width: 375, height: 667 },
  ],
  태블릿: [
    { name: '갤럭시 탭 S9', width: 800, height: 1280 },
    { name: '갤럭시 탭 S10+', width: 876, height: 1400 },
    { name: '아이패드 미니 6세대', width: 744, height: 1133 },
    { name: '아이패드 10세대', width: 820, height: 1180 },
    { name: '아이패드 프로 11″ M4', width: 834, height: 1210 },
    { name: '아이패드 프로 13″ M4', width: 1032, height: 1376 },
  ],
}
