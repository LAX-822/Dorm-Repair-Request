import http from './http'

export const getAdminUsers = () => http.get('/admin/users')
export const createAdminUser = (payload) => http.post('/admin/users', payload)
export const updateAdminUser = (id, payload) => http.put(`/admin/users/${id}`, payload)
export const updateUserStatus = (id, status) => http.patch(`/admin/users/${id}/status`, { status })
export const resetAdminUserPassword = (id, newPassword) =>
  http.post(`/admin/users/${id}/reset-password`, newPassword ? { newPassword } : {})
export const getAdminCategories = () => http.get('/admin/categories')
export const createAdminCategory = (payload) => http.post('/admin/categories', payload)
export const updateAdminCategory = (id, payload) => http.put(`/admin/categories/${id}`, payload)
export const deleteAdminCategory = (id) => http.delete(`/admin/categories/${id}`)
export const getAdminStats = () => http.get('/admin/stats')
