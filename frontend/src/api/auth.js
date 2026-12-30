/**
 * 【代码分类】接口层（前端认证 API 模块）—— 成员 2 负责
 * 【核心功能】封装登录、学生注册、找回密码、当前用户信息拉取、个人资料修改与自助改密接口。
 */
import http from './http'

export function login(payload) {
  return http.post('/auth/login', payload)
}

export function registerStudent(payload) {
  return http.post('/auth/register', payload)
}

export function requestPasswordRecovery(payload) {
  return http.post('/auth/password-recovery', payload)
}

export function getCurrentUser() {
  return http.get('/auth/me')
}

export function updateProfile(payload) {
  return http.put('/auth/profile', payload)
}

export function changePassword(payload) {
  return http.post('/auth/change-password', payload)
}

export function logout() {
  return http.post('/auth/logout')
}
