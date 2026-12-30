/**
 * 【代码分类】接口层（前端报修工单 API 模块）—— 成员 2 负责
 * 【核心功能】封装宿舍/分类字典、维修员负载、防重检测、AI 诊断、工单全生命周期操作、
 * 双阶段图片上传与 Blob 鉴权流拉取、评价及催单等全部报修接口。
 */
import http from './http'

export function getBuildings() {
  return http.get('/repairs/buildings')
}

export function getRooms(buildingId) {
  return http.get('/repairs/rooms', { params: { buildingId } })
}

export function getCategories() {
  return http.get('/repairs/categories')
}

export function getWorkers() {
  return http.get('/repairs/workers')
}

export function getWorkerLoads() {
  return http.get('/repairs/worker-loads')
}

export function checkDuplicateRepairs(roomId, category) {
  return http.get('/repairs/duplicate-check', { params: { roomId, category } })
}

export function submitRepair(payload) {
  return http.post('/repairs', payload)
}

export function getRepairs() {
  return http.get('/repairs')
}

export function getRepairStats() {
  return http.get('/repairs/stats')
}

export function suggestRepair(payload) {
  return http.post('/repairs/suggest', payload)
}

export function getRepairDetail(id) {
  return http.get(`/repairs/${id}`)
}

export function getRepairAttachments(id) {
  return http.get(`/repairs/${id}/attachments`)
}

export function uploadRepairAttachment(id, file, stage) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post(`/repairs/${id}/attachments`, formData, stage ? { params: { stage } } : undefined)
}

export function getAttachmentContent(id) {
  return http.get(`/attachments/${id}/content`, { responseType: 'blob' })
}

export function deleteRepairAttachment(id) {
  return http.delete(`/attachments/${id}`)
}

export function getRepairHandling(id) {
  return http.get(`/repairs/${id}/handling`)
}

export function getRepairEvaluation(id) {
  return http.get(`/repairs/${id}/evaluation`)
}

export function evaluateRepair(id, payload) {
  return http.post(`/repairs/${id}/evaluation`, payload)
}

export function assignRepair(id, payload) {
  return http.post(`/repairs/${id}/assign`, payload)
}

export function handleRepair(id, payload) {
  return http.post(`/repairs/${id}/handle`, payload)
}

export function rejectRepair(id, payload) {
  return http.post(`/repairs/${id}/reject`, payload)
}

export function remindRepair(id) {
  return http.post(`/repairs/${id}/remind`)
}

export function cancelRepair(id) {
  return http.post(`/repairs/${id}/cancel`)
}
