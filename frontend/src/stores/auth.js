import { defineStore } from 'pinia'
import { getMe, logout } from '@/api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({ user: null }),
  actions: {
    async refresh() {
      try {
        this.user = await getMe()
      } catch (error) {
        this.user = null
        throw error
      }
    },
    async signOut() {
      await logout()
      this.user = null
    },
  },
})
