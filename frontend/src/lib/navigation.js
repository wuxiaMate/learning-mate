// 소셜 로그인 제공자 화면처럼 앱 밖 주소로 브라우저를 옮겨요. (테스트에서 바꿔 끼울 수 있게 따로 둬요)
export function redirectTo(url) {
  window.location.assign(url)
}
