import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/api'

export interface UserProfile {
  id: number
  username: string
  role: string
  permission?: string
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem('addax_token') || '')
  const user = ref<UserProfile | null>(
    (() => {
      try {
        const raw = localStorage.getItem('addax_user')
        return raw ? JSON.parse(raw) : null
      } catch {
        return null
      }
    })()
  )

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => user.value?.role === 'ROLE_ADMIN')

  async function login(username: string, password: string) {
    const res = await authApi.login({ username, password })
    token.value = res.data.token
    user.value = {
      id: res.data.id,
      username: res.data.username,
      role: res.data.role,
      permission: res.data.permission
    }
    localStorage.setItem('addax_token', token.value)
    localStorage.setItem('addax_user', JSON.stringify(user.value))
  }

  async function fetchMe() {
    if (!token.value) return
    const res = await authApi.me()
    user.value = res.data
    localStorage.setItem('addax_user', JSON.stringify(user.value))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('addax_token')
    localStorage.removeItem('addax_user')
  }

  return { token, user, isLoggedIn, isAdmin, login, fetchMe, logout }
})
