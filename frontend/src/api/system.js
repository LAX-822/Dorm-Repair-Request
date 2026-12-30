/**
 * 【代码分类】接口层（前端系统健康检查 API 模块）—— 成员 2 负责
 * 【核心功能】封装 /api/health 服务与数据库存活探测接口，供登录页实时状态徽标调用。
 */
import http from './http'

export function getHealth() {
  return http.get('/health')
}
