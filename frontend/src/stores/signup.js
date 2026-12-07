import { defineStore } from 'pinia'

// 가입 단계 사이에 넘길 화면 값 (계정 정보는 서버 세션에 보관)
// - suggestedNickname: 소셜 프로필 이름, 무호 입력칸 기본값
// - 새로고침하면 비워짐 → 무호를 직접 입력
export const useSignupStore = defineStore('signup', {
  state: () => ({ suggestedNickname: '' }),
})
