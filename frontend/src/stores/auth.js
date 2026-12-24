import { defineStore } from 'pinia'
import { getMe, logout } from '@/api/auth'
import { updateMyNickname, updateMyOccupation } from '@/api/users'

export const useAuthStore = defineStore('auth', {
  state: () => ({ user: null }),
  actions: {
    // /me에서 현재 세션의 사용자 정보를 읽어 Pinia에 저장해요.
    async refresh() {
      try {
        this.user = await getMe()
      } catch (error) {
        // 사용자 정보를 비우고 실패 응답을 라우터 가드로 넘겨요.
        this.user = null
        throw error
      }
    },
    async changeNickname(nickname) {
      const updatedUser = await updateMyNickname(nickname)
      if (this.user?.id === updatedUser.id) this.user = updatedUser
    },
    async changeOccupation(occupation) {
      const updatedUser = await updateMyOccupation(occupation)
      if (!this.user || this.user.id === updatedUser.id) this.user = updatedUser
    },
    // 백엔드 로그아웃이 성공하면 Pinia의 사용자 정보도 비워요.
    async signOut() {
      await logout()
      this.user = null
    },
  },
})
