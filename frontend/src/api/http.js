/**
 * 【代码分类】接口层（前端 Axios 请求底座）
 * 【核心功能】统一封装 Axios 实例、Bearer JWT 自动注入、FormData 边界处理、
 * ApiResponse 响应解包、401 登录失效回调以及 Blob 鉴权流透传。
 */
import axios from 'axios'
import { clearAuthStorage, getStoredToken } from '@/utils/storage'

let unauthorizedHandler = null

/** 注册全局 401 未授权回调（由 auth store 注入，用于在令牌失效时同步清空内存态） */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

const http = axios.create({
  // 开发环境默认走 Vite 代理（/api -> http://127.0.0.1:8080）；跨源部署时通过 VITE_API_BASE_URL 指定完整地址
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 10000,
})

// 请求拦截器：自动注入 Bearer JWT 令牌；上传 FormData 时移除手写 Content-Type 让浏览器自动带 boundary
http.interceptors.request.use((config) => {
  const token = getStoredToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  if (config.data instanceof FormData) {
    config.headers.delete?.('Content-Type')
  }
  return config
})

const STATUS_MESSAGES = {
  400: '请求参数有误，请检查后重试',
  401: '账号或密码错误',
  403: '没有权限执行该操作',
  404: '请求的资源不存在',
  405: '请求方式不被支持',
  408: '请求超时，请稍后重试',
  415: '请求格式不被支持',
  500: '服务器开小差了，请稍后重试',
  503: '服务暂时不可用，请稍后重试',
}

// 响应拦截器：成功时解包为后端 ApiResponse；失败时解析 Blob/JSON 错误文案并处理 401 会话过期
http.interceptors.response.use(
  (response) => response.data,
  async (error) => {
    const status = error.response?.status
    let data = error.response?.data
    if (typeof Blob !== 'undefined' && data instanceof Blob && data.type?.includes('application/json')) {
      try {
        data = JSON.parse(await data.text())
      } catch {
        // 忽略非 JSON Blob 解析失败，走默认状态码文案
      }
    }
    const url = String(error.config?.url || '')
    const isLoginRequest = url.includes('/auth/login')
    const skipAuthRedirect = isLoginRequest || url.includes('/auth/me') || url.includes('/auth/logout')

    if (status === 401 && !isLoginRequest) {
      if (typeof unauthorizedHandler === 'function') {
        unauthorizedHandler()
      } else {
        clearAuthStorage()
      }
    }

    // 非登录接口返回 401：会话失效，清理本地登录态并回到登录页
    if (status === 401 && !skipAuthRedirect) {
      const current = `${window.location.pathname}${window.location.search}`
      if (!window.location.pathname.startsWith('/login')) {
        window.location.replace(`/login?expired=1&redirect=${encodeURIComponent(current)}`)
      }
    }

    let message = ''
    if (typeof data === 'object' && data !== null && typeof data.message === 'string') {
      message = data.message
    }

    if (!message) {
      if (error.code === 'ECONNABORTED') {
        message = '请求超时，请稍后重试'
      } else if (!error.response) {
        message = '无法连接到服务器，请确认后端服务已启动'
      } else {
        message = STATUS_MESSAGES[status] || '请求失败，请稍后重试'
      }
    }

    // 统一成可直接展示给用户的错误对象，同时保留 status 供路由守卫判断
    error.message = message
    error.status = status
    return Promise.reject(error)
  },
)

export default http
