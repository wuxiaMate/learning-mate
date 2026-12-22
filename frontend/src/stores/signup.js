import { defineStore } from 'pinia'

// 가입 단계 사이에 넘길 화면 값 (소셜 계정·약관 동의는 서버 세션에 보관)
// - suggestedNickname: 소셜 프로필 이름, 무호 입력칸 기본값
// - nickname: 2단계에서 확인을 마친 무호, 4단계(문파) 가입 요청에 사용
// - occupation: 3단계에서 고른 직업 코드, 4단계 가입 요청에 사용
// - 새로고침하면 비워짐 → 무호 단계부터 다시
export const useSignupStore = defineStore('signup', {
  state: () => ({ suggestedNickname: '', nickname: '', occupation: '' }),
})
