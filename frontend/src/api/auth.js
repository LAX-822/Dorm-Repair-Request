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
