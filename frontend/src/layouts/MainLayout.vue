<!--
  【代码分类】前端界面与交互实现（响应式主布局）—— 成员 4 负责
  【核心功能】三态响应式主框架（桌面完整侧边栏 / 平板紧凑图标栏 / 手机抽屉菜单）、
  顶部导航栏、通知铃铛挂载以及个人资料编辑与自助修改密码弹窗。
-->
<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  Close,
  House,
  Lock,
  Menu,
  SwitchButton,
  Tickets,
  Tools,
  Setting,
} from '@element-plus/icons-vue'

import BrandMark from '@/components/BrandMark.vue'
import NotificationBell from '@/components/NotificationBell.vue'
import { changePassword } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const sidebarOpen = ref(false)
const passwordDialogVisible = ref(false)
const changingPassword = ref(false)
const passwordForm = reactive({
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
})
const pageTitle = computed(() => route.meta.title || '工作台')

const repairNavItems = computed(() => {
  switch (auth.role) {
    case 'STUDENT':
      return [
        { label: '故障报修与我的工单', icon: Tools, route: 'repairs' },
      ]
    case 'WORKER':
      return [
        { label: '维修工单', icon: Tickets, route: 'repairs' },
      ]
    case 'ADMIN':
      return [
        { label: '工单总览与分配', icon: Tickets, route: 'repairs' },
        { label: '管理员控制台', icon: Setting, route: 'admin' },
      ]
    default:
      return []
  }
})

watch(
  () => route.fullPath,
  () => {
    sidebarOpen.value = false
  },
)

function openPasswordDialog() {
  passwordForm.currentPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordDialogVisible.value = true
}

async function submitPasswordChange() {
  if (changingPassword.value) return
  if (!passwordForm.currentPassword || !passwordForm.newPassword || !passwordForm.confirmPassword) {
    ElMessage.warning('请填写原密码、新密码和确认密码')
    return
  }
  if (passwordForm.newPassword.length < 6 || passwordForm.newPassword.length > 72) {
    ElMessage.warning('新密码长度需为 6 到 72 位')
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  if (passwordForm.newPassword === passwordForm.currentPassword) {
    ElMessage.warning('新密码不能与原密码相同')
    return
  }
  changingPassword.value = true
  try {
    await changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    passwordDialogVisible.value = false
    ElMessage.success('密码修改成功，下次登录请使用新密码')
  } catch (error) {
    ElMessage.error(error?.message || '密码修改失败')
  } finally {
    changingPassword.value = false
  }
}

async function handleUserCommand(command) {
  if (command === 'password') {
    openPasswordDialog()
    return
  }
  if (command !== 'logout') return

  try {
    await ElMessageBox.confirm('退出后需要重新登录才能进入工作台。', '确认退出登录？', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning',
      customClass: 'dorm-confirm-box',
    })
  } catch {
    return
  }

  await auth.logout()
  ElMessage.success('已安全退出登录')
  await router.replace({ name: 'login' })
}
</script>

<template>
  <div class="app-shell">
    <!-- 侧边导航 -->
    <aside class="sidebar" :class="{ 'is-open': sidebarOpen }" aria-label="主导航">
      <div class="sidebar-head">
        <BrandMark :size="40" />
        <div class="sidebar-wordmark">
          <strong>DormCare</strong>
          <span>宿舍报修系统</span>
        </div>
        <button type="button" class="sidebar-close" aria-label="关闭导航" @click="sidebarOpen = false">
          <el-icon><Close /></el-icon>
        </button>
      </div>

      <nav class="side-nav">
        <p class="nav-label">工作台</p>
        <router-link
          :to="{ name: 'dashboard' }"
          class="nav-item"
          active-class="is-active"
          title="工作台"
          aria-label="工作台"
        >
          <el-icon><House /></el-icon>
          <span>工作台</span>
        </router-link>

        <template v-if="repairNavItems.length">
          <p class="nav-label nav-label-spaced">
            报修服务
          </p>
          <router-link
            v-for="item in repairNavItems"
            :key="item.label"
            :to="{ name: item.route }"
            class="nav-item"
            active-class="is-active"
            :title="item.label"
            :aria-label="item.label"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </router-link>
        </template>
      </nav>

      <div class="sidebar-foot">
        <div class="phase-card">
          <span class="phase-tag">SERVICE FLOW</span>
          <strong>报修闭环已上线</strong>
          <p>登录、报修、派单、处理、评价等功能均已就绪。</p>
        </div>
        <p class="sidebar-copy">© 2026 DormCare</p>
      </div>
    </aside>

    <div v-if="sidebarOpen" class="sidebar-mask" aria-hidden="true" @click="sidebarOpen = false"></div>

    <!-- 主区域 -->
    <div class="main-area">
      <header class="topbar">
        <div class="topbar-left">
          <button type="button" class="menu-btn" aria-label="打开导航" @click="sidebarOpen = true">
            <el-icon><Menu /></el-icon>
          </button>
          <div class="topbar-heading">
            <span class="topbar-kicker">学生宿舍报修系统</span>
            <h1 class="topbar-title">{{ pageTitle }}</h1>
          </div>
        </div>

        <div class="topbar-right">
          <NotificationBell />
          <span class="phase-chip">
            <i aria-hidden="true"></i>
            核心功能 · 已上线
          </span>

          <el-dropdown trigger="click" placement="bottom-end" @command="handleUserCommand">
            <button type="button" class="user-trigger" aria-label="打开账号菜单">
              <span class="user-avatar">{{ auth.avatarText }}</span>
              <span class="user-meta">
                <strong>{{ auth.displayName }}</strong>
                <small>{{ auth.roleName }}</small>
              </span>
              <el-icon class="user-caret"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password" :icon="Lock">修改密码</el-dropdown-item>
                <el-dropdown-item divided command="logout" :icon="SwitchButton">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="page-content">
        <router-view />
      </main>
    </div>

    <el-dialog v-model="passwordDialogVisible" title="修改登录密码" width="420px">
      <el-form label-position="top">
        <el-form-item label="原密码">
          <el-input
            v-model="passwordForm.currentPassword"
            type="password"
            show-password
            autocomplete="current-password"
            placeholder="请输入当前登录密码"
          />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input
            v-model="passwordForm.newPassword"
            type="password"
            show-password
            maxlength="72"
            autocomplete="new-password"
            placeholder="6 到 72 位"
          />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input
            v-model="passwordForm.confirmPassword"
            type="password"
            show-password
            maxlength="72"
            autocomplete="new-password"
            placeholder="请再次输入新密码"
            @keyup.enter="submitPasswordChange"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="changingPassword" @click="submitPasswordChange">保存新密码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.app-shell {
  --sidebar-width: 252px;
  min-height: 100vh;
  background: #f2f5f3;
}

/* ---------- 侧边栏 ---------- */
.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 50;
  display: flex;
  flex-direction: column;
  width: var(--sidebar-width);
  padding: 26px 16px 20px;
  overflow-y: auto;
  color: #eaf2ef;
  background:
    radial-gradient(560px 260px at 0% 0%, rgba(39, 116, 118, 0.5) 0%, transparent 70%),
    linear-gradient(180deg, #0c2a34 0%, #0a232d 100%);
}

.sidebar::after {
  position: absolute;
  right: -110px;
  bottom: -140px;
  width: 300px;
  height: 300px;
  pointer-events: none;
  content: '';
  border: 1px solid rgba(242, 180, 90, 0.1);
  border-radius: 50%;
  box-shadow: 0 0 0 44px rgba(242, 180, 90, 0.025);
}

.sidebar-head {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 8px 28px;
}

.sidebar-wordmark {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.sidebar-wordmark strong {
  font-size: 18px;
  font-weight: 700;
  color: #fffaf0;
}

.sidebar-wordmark span {
  margin-top: 3px;
  font-size: 10.5px;
  letter-spacing: 0.1em;
  color: rgba(234, 242, 239, 0.45);
}

.sidebar-close {
  display: none;
  width: 32px;
  height: 32px;
  margin-left: auto;
  color: rgba(234, 242, 239, 0.7);
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 10px;
  place-items: center;
}

.side-nav {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nav-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 11px;
  margin: 10px 0 8px;
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.16em;
  color: rgba(234, 242, 239, 0.35);
}

.nav-label-spaced {
  margin-top: 24px;
}

.nav-label-note {
  font-size: 9.5px;
  font-weight: 500;
  letter-spacing: 0.04em;
  color: rgba(234, 242, 239, 0.28);
}

.nav-item,
.nav-item:visited {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  font-size: 13.5px;
  line-height: 1.4;
  color: rgba(234, 242, 239, 0.68);
  border-radius: 11px;
  transition:
    color 0.2s ease,
    background 0.2s ease;
}

.nav-item .el-icon {
  font-size: 17px;
}

a.nav-item:hover {
  color: #fffaf0;
  background: rgba(255, 255, 255, 0.06);
}

.nav-item.is-active {
  font-weight: 600;
  color: #fffaf0;
  background: linear-gradient(100deg, rgba(242, 180, 90, 0.22) 0%, rgba(242, 180, 90, 0.07) 100%);
  box-shadow: inset 2px 0 0 var(--amber-500);
}

.nav-item.is-planned {
  color: rgba(234, 242, 239, 0.4);
  cursor: default;
}

.nav-item.is-planned em {
  padding: 2px 6px;
  margin-left: auto;
  font-size: 9.5px;
  font-style: normal;
  color: rgba(234, 242, 239, 0.4);
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 999px;
}

.sidebar-foot {
  position: relative;
  z-index: 1;
  padding-top: 24px;
  margin-top: auto;
}

.phase-card {
  padding: 14px;
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.07);
  border-radius: 14px;
}

.phase-tag {
  display: inline-block;
  margin-bottom: 8px;
  font-family: var(--font-mono);
  font-size: 9.5px;
  font-weight: 600;
  letter-spacing: 0.12em;
  color: var(--amber-500);
}

.phase-card strong {
  display: block;
  margin-bottom: 5px;
  font-size: 13px;
  font-weight: 600;
  color: #fffaf0;
}

.phase-card p {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: rgba(234, 242, 239, 0.5);
}

.sidebar-copy {
  margin: 16px 0 0;
  font-size: 10.5px;
  text-align: center;
  color: rgba(234, 242, 239, 0.28);
}

/* ---------- 主区域 ---------- */
.main-area {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  margin-left: var(--sidebar-width);
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  height: 78px;
  padding: 0 clamp(18px, 3vw, 38px);
  background: rgba(245, 247, 245, 0.86);
  border-bottom: 1px solid rgba(12, 42, 52, 0.06);
  backdrop-filter: blur(14px);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 13px;
  min-width: 0;
}

.menu-btn {
  display: none;
  width: 38px;
  height: 38px;
  font-size: 19px;
  color: var(--ink-800);
  background: #fff;
  border: 1px solid #e1e8e4;
  border-radius: 11px;
  place-items: center;
}

.topbar-heading {
  min-width: 0;
}

.topbar-kicker {
  display: block;
  margin-bottom: 2px;
  font-size: 10.5px;
  font-weight: 500;
  letter-spacing: 0.08em;
  color: #8a9a9c;
}

.topbar-title {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  line-height: 1.25;
  letter-spacing: -0.01em;
  color: var(--ink-900);
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex: 0 0 auto;
}

.phase-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 11px;
  font-size: 11.5px;
  color: #52696e;
  white-space: nowrap;
  background: #fff;
  border: 1px solid #e1e8e4;
  border-radius: 999px;
}

.phase-chip i {
  width: 6px;
  height: 6px;
  background: var(--teal-500);
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(27, 146, 132, 0.12);
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 9px 5px 5px;
  color: inherit;
  background: #fff;
  border: 1px solid #e1e8e4;
  border-radius: 14px;
  transition:
    border-color 0.2s ease,
    box-shadow 0.2s ease;
}

.user-trigger:hover {
  border-color: #bcd1cb;
  box-shadow: 0 6px 18px rgba(12, 42, 52, 0.06);
}

.user-avatar {
  display: grid;
  width: 34px;
  height: 34px;
  font-size: 13.5px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(145deg, #1c8b7f 0%, #0e5f56 100%);
  border-radius: 10px;
  place-items: center;
}

.user-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
}

.user-meta strong {
  max-width: 96px;
  overflow: hidden;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-900);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-meta small {
  margin-top: 2px;
  font-size: 10.5px;
  color: #809194;
}

.user-caret {
  font-size: 12px;
  color: #93a2a4;
}

.page-content {
  flex: 1;
  width: 100%;
  max-width: 1500px;
  padding: 28px clamp(18px, 3vw, 38px) 46px;
  margin: 0 auto;
}

/* ---------- 中等宽度（笔记本缩放、窄窗口、平板横屏）：侧边栏收成图标栏，保持可见 ---------- */
@media (min-width: 641px) and (max-width: 1180px) {
  .app-shell {
    --sidebar-width: 78px;
  }

  .sidebar {
    padding: 22px 12px 18px;
  }

  .sidebar::after {
    display: none;
  }

  .sidebar-head {
    justify-content: center;
    padding: 0 0 22px;
  }

  .sidebar-wordmark,
  .nav-label,
  .nav-item > span,
  .sidebar-foot {
    display: none;
  }

  .side-nav {
    align-items: center;
    gap: 8px;
  }

  .nav-item,
  .nav-item:visited {
    justify-content: center;
    width: 48px;
    height: 46px;
    padding: 0;
    gap: 0;
    border-radius: 14px;
  }

  .nav-item .el-icon {
    font-size: 19px;
  }

  .nav-item.is-active {
    box-shadow: inset 0 0 0 1px rgba(242, 180, 90, 0.24);
  }

  .sidebar-mask {
    display: none;
  }
}

/* ---------- 小屏：侧边栏改为抽屉，通过左上角按钮打开 ---------- */
@media (max-width: 640px) {
  .sidebar {
    box-shadow: 24px 0 60px rgba(4, 18, 24, 0.25);
    transform: translateX(-100%);
    transition: transform 0.28s ease;
  }

  .sidebar.is-open {
    transform: translateX(0);
  }

  .sidebar-mask {
    position: fixed;
    inset: 0;
    z-index: 45;
    background: rgba(5, 20, 26, 0.5);
    backdrop-filter: blur(2px);
  }

  .sidebar-close,
  .menu-btn {
    display: grid;
  }

  .main-area {
    margin-left: 0;
  }

  .topbar {
    height: 68px;
  }
}

@media (max-width: 720px) {
  .phase-chip {
    display: none;
  }

  .topbar {
    gap: 12px;
    padding: 0 16px;
  }

  .page-content {
    padding: 22px 16px 36px;
  }
}

@media (max-width: 480px) {
  .user-meta {
    display: none;
  }

  .user-trigger {
    padding: 4px;
    border-radius: 12px;
  }

  .user-caret {
    display: none;
  }

  .topbar-kicker {
    display: none;
  }
}
</style>
