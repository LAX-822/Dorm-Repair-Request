import http from './http'

export const getNotifications = (limit = 50) => http.get('/notifications', { params: { limit } })
export const getUnreadNotificationCount = () => http.get('/notifications/unread-count')
export const markNotificationRead = (id) => http.patch(`/notifications/${id}/read`)
export const markAllNotificationsRead = () => http.patch('/notifications/read-all')
