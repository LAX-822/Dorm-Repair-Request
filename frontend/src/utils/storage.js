/**
 * 【代码分类】前端界面与交互实现（本地存储封装）—— 成员 4 负责
 * 【核心功能】安全封装 localStorage 中 JWT 令牌与用户信息的读写与清理，容错隐私模式或存储受限场景。
 */
const TOKEN_KEY = 'dorm_repair_token'
const USER_KEY = 'dorm_repair_user'

function safeGet(key) {
  try {
    return window.localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSet(key, value) {
  try {
    window.localStorage.setItem(key, value)
  } catch {
    // 隐私模式或存储空间不足时忽略，内存中的登录态仍然可用
  }
}

function safeRemove(key) {
  try {
    window.localStorage.removeItem(key)
  } catch {
    // 忽略存储异常
  }
}

export function getStoredToken() {
  return safeGet(TOKEN_KEY) || ''
}

export function getStoredUser() {
  const raw = safeGet(USER_KEY)
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw)
    return parsed && typeof parsed === 'object' ? parsed : null
  } catch {
    safeRemove(USER_KEY)
    return null
  }
}

export function setAuthStorage(token, user) {
  safeSet(TOKEN_KEY, token)
  safeSet(USER_KEY, JSON.stringify(user))
}

export function clearAuthStorage() {
  safeRemove(TOKEN_KEY)
  safeRemove(USER_KEY)
}
