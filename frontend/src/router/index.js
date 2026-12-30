/**
 * 【代码分类】前端界面与交互实现（路由与鉴权守卫）—— 成员 4 负责
 * 【核心功能】Vue Router 路由表配置与全局前置守卫：校验登录态、页面刷新后自动调用 /api/auth/me 恢复会话、
 * 基于角色 meta 控制后台路由访问并防止开放重定向。
 */
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录', public: true },
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '工作台', requiresAuth: true },
      },
      {
        path: 'repairs',
        name: 'repairs',
        component: () => import('@/views/RepairsView.vue'),
        meta: { title: '工单管理', requiresAuth: true },
      },
      {
        path: 'admin',
        name: 'admin',
        component: () => import('@/views/AdminView.vue'),
        meta: { title: '管理员控制台', requiresAuth: true, roles: ['ADMIN'] },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面未找到', public: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  const appTitle = 'DormCare 宿舍报修系统'
  document.title = to.meta.title ? `${to.meta.title} · ${appTitle}` : appTitle

  // 登录页：如果本地已有令牌，先向后端确认，有效则直接进入工作台
  if (to.name === 'login' && auth.token) {
    if (!auth.validated) {
      try {
        await auth.fetchCurrentUser()
      } catch (error) {
        if (error.status === 401 || error.status === 503) {
          auth.reset()
        }
      }
    }
    if (auth.isLoggedIn) {
      return { name: 'dashboard' }
    }
    return true
  }

  if (!to.meta.requiresAuth) {
    return true
  }

  if (!auth.token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (!auth.validated) {
    try {
      await auth.fetchCurrentUser()
    } catch (error) {
      if (error.status === 401) {
        auth.reset()
        return { name: 'login', query: { expired: '1', redirect: to.fullPath } }
      }
      // 后端暂时不可达时保留本地会话，由工作台展示离线状态
    }
  }

  if (to.meta.roles && !to.meta.roles.includes(auth.role)) {
    return { name: 'dashboard' }
  }

  return true
})

export default router
