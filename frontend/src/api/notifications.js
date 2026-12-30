/**
 * 【代码分类】接口层（前端站内通知 API 模块）—— 成员 2 负责
 * 【核心功能】封装通知列表查询、未读数统计、单条已读与一键全部已读接口。
 */
import http from './http'

export const getNotifications = (limit = 50) => http.get('/notifications', { params: { limit } })
export const getUnreadNotificationCount = () => http.get('/notifications/unread-count')
export const markNotificationRead = (id) => http.patch(`/notifications/${id}/read`)
export const markAllNotificationsRead = () => http.patch('/notifications/read-all')
