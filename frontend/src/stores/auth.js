/**
 * 【代码分类】前端界面与交互实现（Pinia 状态管理）—— 成员 4 负责
 * 【核心功能】集中管理当前登录用户的 JWT 令牌、个人资料、角色判断、会话持久化与 401 自动登出清理。
 */
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  getCurrentUser,
  login as loginRequest,
  logout as logoutRequest,
  updateProfile as updateProfileRequest,
} from '@/api/auth'
import { setUnauthorizedHandler } from '@/api/http'
import {
  clearAuthStorage,
  getStoredToken,
  getStoredUser,
  setAuthStorage,
} from '@/utils/storage'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getStoredToken())
  const user = ref(getStoredUser())
  // 本次页面加载后是否已向后端确认过令牌；刷新页面后需要重新确认
  const validated = ref(false)

  setUnauthorizedHandler(() => {
    reset()
  })

  const isLoggedIn = computed(() => Boolean(token.value && user.value))
  const role = computed(() => user.value?.role || '')
  const roleName = computed(() => user.value?.roleName || '')
  const displayName = computed(() => user.value?.realName || user.value?.username || '同学')
  const avatarText = computed(() => {
    const name = displayName.value.trim()
    return name ? name.slice(0, 1).toUpperCase() : 'D'
  })

  async function login(credentials) {
    const response = await loginRequest(credentials)
    token.value = response.data.token
    user.value = response.data.user
    validated.value = true
    setAuthStorage(token.value, user.value)
    return response.data
  }

  async function fetchCurrentUser() {
    if (!token.value) return null
    const response = await getCurrentUser()
    user.value = response.data
    validated.value = true
    setAuthStorage(token.value, user.value)
    return user.value
  }

  async function saveProfile(payload) {
    const response = await updateProfileRequest(payload)
    user.value = response.data
    setAuthStorage(token.value, user.value)
    return user.value
  }

  function reset() {
    token.value = ''
    user.value = null
    validated.value = false
    clearAuthStorage()
  }

  async function logout() {
    try {
      if (token.value) {
        await logoutRequest()
      }
    } catch {
      // JWT 无状态，即使服务端调用失败也继续清理本地登录态
    } finally {
      reset()
    }
  }

  return {
    token,
    user,
    validated,
    isLoggedIn,
    role,
    roleName,
    displayName,
    avatarText,
    login,
    fetchCurrentUser,
    saveProfile,
    logout,
    reset,
  }
})
