import http from './http'

export function getBuildings() {
  return http.get('/repairs/buildings')
}

export function getRooms(buildingId) {
  return http.get('/repairs/rooms', { params: { buildingId } })
}

export function getWorkers() {
  return http.get('/repairs/workers')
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

export function getRepairDetail(id) {
  return http.get(`/repairs/${id}`)
}

export function assignRepair(id, payload) {
  return http.post(`/repairs/${id}/assign`, payload)
}

export function handleRepair(id, payload) {
  return http.post(`/repairs/${id}/handle`, payload)
}
