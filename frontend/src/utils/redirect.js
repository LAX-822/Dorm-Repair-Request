/**
 * 只允许站内跳转，避免登录后的 redirect 参数被用于开放重定向。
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
