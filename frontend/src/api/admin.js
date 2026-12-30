/**
 * 【代码分类】接口层（前端管理员治理 API 模块）—— 成员 2 负责
 * 【核心功能】封装后台用户/角色/重置密码、报修分类、宿舍楼栋与房间级联管理、绩效统计及操作审计接口。
 */
import http from './http'

export const getAdminUsers = () => http.get('/admin/users')
export const createAdminUser = (payload) => http.post('/admin/users', payload)
export const updateUserStatus = (id, status) => http.patch(`/admin/users/${id}/status`, { status })
export const updateAdminUser = (id, payload) => http.put(`/admin/users/${id}`, payload)
export const resetAdminUserPassword = (id, password) => http.patch(`/admin/users/${id}/password`, { password })
export const getAdminCategories = () => http.get('/admin/categories')
export const createAdminCategory = (payload) => http.post('/admin/categories', payload)
export const updateAdminCategory = (id, payload) => http.put(`/admin/categories/${id}`, payload)
export const deleteAdminCategory = (id) => http.delete(`/admin/categories/${id}`)
export const getAdminStats = () => http.get('/admin/stats')
export const getAdminWorkerStats = () => http.get('/admin/worker-stats')
export const getAdminBuildings = () => http.get('/admin/buildings')
export const createAdminBuilding = (payload) => http.post('/admin/buildings', payload)
export const updateAdminBuilding = (id, payload) => http.put(`/admin/buildings/${id}`, payload)
export const updateAdminBuildingStatus = (id, status) => http.patch(`/admin/buildings/${id}/status`, { status })
export const getAdminRooms = (buildingId) => http.get('/admin/rooms', { params: { buildingId } })
export const createAdminRoom = (payload) => http.post('/admin/rooms', payload)
export const updateAdminRoom = (id, payload) => http.put(`/admin/rooms/${id}`, payload)
export const updateAdminRoomStatus = (id, status) => http.patch(`/admin/rooms/${id}/status`, { status })
export const getAdminAuditEvents = (limit = 100) => http.get('/admin/audit-events', { params: { limit } })
