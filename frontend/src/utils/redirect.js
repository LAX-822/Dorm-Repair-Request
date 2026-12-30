/**
 * 【代码分类】前端界面与交互实现（前端安全工具）—— 成员 4 负责
 * 【核心功能】只允许同源站内路径跳转，避免登录后的 redirect 参数被利用实施开放重定向攻击。
 */
export function resolveSafeRedirect(value, fallback = '/dashboard') {
  if (typeof value !== 'string' || value.length === 0) return fallback
  try {
    const url = new URL(value, window.location.origin)
    if (url.origin !== window.location.origin) return fallback
    if (url.pathname === '/login' || url.pathname.startsWith('/login/')) return fallback
    return `${url.pathname}${url.search}${url.hash}`
  } catch {
    return fallback
  }
}
