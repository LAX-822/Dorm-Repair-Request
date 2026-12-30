<!--
  【代码分类】前端界面与交互实现（业务视图）—— 成员 4 负责
  【核心功能】学生、维修员、管理员三端个性化工作台概览仪表盘、关键指标卡片与快捷入口。
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  CircleCheck,
  Connection,
  Edit,
  Refresh,
  Setting,
  Tickets,
  Tools,
  User,
} from '@element-plus/icons-vue'

import { getBuildings, getRooms } from '@/api/repairs'
import { getHealth } from '@/api/system'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime, formatTime, formatToday, greetingFor } from '@/utils/format'

const auth = useAuthStore()

const todayLabel = formatToday()
const greeting = greetingFor()
const apiBaseLabel = import.meta.env.VITE_API_BASE_URL || `${window.location.origin}/api`

const checkingHealth = ref(false)
const profileDialog = ref(false)
const savingProfile = ref(false)
const dormBuildings = ref([])
const dormRooms = ref([])
const profileForm = reactive({
  realName: '',
  gender: 0,
  phone: '',
  email: '',
  buildingName: '',
  roomNo: '',
})
const health = reactive({
  backend: null,
  database: null,
  checkedAt: null,
  message: '',
})
let healthTimer = null

const roleDescription = computed(() => {
  switch (auth.role) {
    case 'STUDENT':
      return '宿舍报修申请人'
    case 'WORKER':
      return '维修服务处理人'
    case 'ADMIN':
      return '系统与工单管理员'
    default:
      return '系统用户'
  }
})

const roleSubtitle = computed(() => {
  switch (auth.role) {
    case 'STUDENT':
      return '你可以在工单管理中提交报修、查看处理进度，并在完工后评价服务。'
    case 'WORKER':
      return '你可以在维修工单中处理已分配的工单，查看处理记录并填写完工说明。'
    case 'ADMIN':
      return '你可以在工单管理中完成派单、改派或取消，并在管理员控制台管理用户与分类。'
    default:
      return '欢迎使用 DormCare 宿舍报修系统。'
  }
})

const profileItems = computed(() => {
  const user = auth.user || {}
  const items = [
    { label: '登录账号', value: user.username || '—' },
    { label: '手机号', value: user.phone || '未填写' },
  ]

  if (user.role === 'STUDENT') {
    items.push(
      { label: '宿舍楼', value: user.buildingName || '未填写' },
      { label: '房间号', value: user.roomNo || '未填写' },
    )
  }

  items.push(
    { label: '电子邮箱', value: user.email || '未填写', wide: true },
    { label: '最近登录', value: formatDateTime(user.lastLoginTime), wide: true },
  )

  return items
})

const backendLabel = computed(() => {
  if (health.backend === null) return '检测中…'
  return health.backend ? '在线' : '无法连接'
})

const databaseLabel = computed(() => {
  if (health.database === null) return '检测中…'
  return health.database ? '已连接' : '连接异常'
})

const backendClass = computed(() => (health.backend === null ? 'is-checking' : health.backend ? 'is-ok' : 'is-bad'))
const databaseClass = computed(() => (health.database === null ? 'is-checking' : health.database ? 'is-ok' : 'is-bad'))

const hasConnectionIssue = computed(() => health.backend === false || health.database === false)

const roadmap = [
  {
    index: '01',
    title: '故障报修',
    description: '学生选择宿舍与故障分类，填写问题描述，提交后即可跟踪进度。',
    icon: Tools,
  },
  {
    index: '02',
    title: '工单派发',
    description: '管理员查看全部工单，为待处理工单指派维修人员，支持已分配工单改派。',
    icon: Tickets,
  },
  {
    index: '03',
    title: '维修处理',
    description: '维修员记录处理中或已完成状态与维修说明，完工后仍可回看历史工单。',
    icon: Setting,
  },
  {
    index: '04',
    title: '完工评价',
    description: '学生对已完成工单进行 1 到 5 星评分并填写评价，每张工单可评价一次。',
    icon: CircleCheck,
  },
]

async function openProfileDialog() {
  const user = auth.user || {}
  Object.assign(profileForm, {
    realName: user.realName || '',
    gender: user.gender ?? 0,
    phone: user.phone || '',
    email: user.email || '',
    buildingName: user.buildingName || '',
    roomNo: user.roomNo || '',
  })
  profileDialog.value = true
  if (auth.role === 'STUDENT') {
    try {
      const response = await getBuildings()
      dormBuildings.value = response?.data || []
      const matched = dormBuildings.value.find((item) => item.name === profileForm.buildingName)
      if (matched) {
        const roomRes = await getRooms(matched.id)
        dormRooms.value = roomRes?.data || []
      } else {
        dormRooms.value = []
      }
    } catch {
      dormBuildings.value = []
      dormRooms.value = []
    }
  }
}

async function onProfileBuildingChange(buildingName) {
  profileForm.roomNo = ''
  const matched = dormBuildings.value.find((item) => item.name === buildingName)
  if (!matched) {
    dormRooms.value = []
    return
  }
  try {
    const response = await getRooms(matched.id)
    dormRooms.value = response?.data || []
  } catch {
    dormRooms.value = []
  }
}

async function submitProfile() {
  if (savingProfile.value) return
  if (!profileForm.realName.trim()) {
    ElMessage.warning('姓名不能为空')
    return
  }
  savingProfile.value = true
  try {
    await auth.saveProfile({
      realName: profileForm.realName.trim(),
      gender: profileForm.gender,
      phone: profileForm.phone.trim(),
      email: profileForm.email.trim(),
      buildingName: auth.role === 'STUDENT' ? profileForm.buildingName : null,
      roomNo: auth.role === 'STUDENT' ? profileForm.roomNo : null,
    })
    profileDialog.value = false
    ElMessage.success('个人资料已更新')
  } catch (error) {
    ElMessage.error(error?.message || '个人资料更新失败')
  } finally {
    savingProfile.value = false
  }
}

async function loadHealth() {
  if (checkingHealth.value) return
  checkingHealth.value = true

  try {
    const response = await getHealth()
    const data = response?.data || {}
    health.backend = data.service === 'dorm-repair-api' && data.status === 'UP'
    health.database = data.database === 'UP'
    health.message = response?.message || ''
    health.checkedAt = new Date()
  } catch (error) {
    const payload = error.response?.data?.data || null
    if (payload?.service === 'dorm-repair-api') {
      // 能收到后端返回的结构化健康信息，说明后端在线，异常出在数据库
      health.backend = true
      health.database = payload.database === 'UP'
      health.message = error.response?.data?.message || error.message
    } else {
      health.backend = false
      health.database = false
      health.message = error.message || '无法连接后端服务'
    }
    health.checkedAt = new Date()
  } finally {
    checkingHealth.value = false
  }
}

onMounted(() => {
  loadHealth()
  healthTimer = window.setInterval(loadHealth, 30000)
})

onBeforeUnmount(() => {
  if (healthTimer) window.clearInterval(healthTimer)
})
</script>

<template>
  <div class="dashboard">
    <!-- 问候区 -->
    <section class="welcome-row">
      <div class="welcome-copy">
        <p class="welcome-date">{{ todayLabel }}</p>
        <h2>{{ greeting }}，{{ auth.displayName }}</h2>
        <p class="welcome-sub">{{ roleSubtitle }}</p>
      </div>
      <div class="role-card">
        <span>当前身份</span>
        <strong>{{ auth.roleName }}</strong>
      </div>
    </section>

    <!-- 核心流程提示 -->
    <section class="hero-card">
      <div class="hero-copy">
        <p class="hero-eyebrow">SERVICE FLOW · READY</p>
        <h3>报修全流程已上线</h3>
        <p class="hero-text">
          从学生提交报修，到管理员派单、维修员处理，再到学生完成评价，核心业务闭环已经打通；登录、会话保持、权限校验与系统状态检测持续运行。
        </p>
        <div class="hero-tags">
          <span><el-icon><CircleCheck /></el-icon>在线报修</span>
          <span><el-icon><CircleCheck /></el-icon>派单流转</span>
          <span><el-icon><CircleCheck /></el-icon>维修记录</span>
          <span><el-icon><CircleCheck /></el-icon>完工评价</span>
        </div>
        <router-link :to="{ name: 'repairs' }" class="hero-action">
          <span>{{ auth.role === 'STUDENT' ? '去提交报修' : auth.role === 'WORKER' ? '查看维修工单' : '进入工单管理' }}</span>
          <el-icon><ArrowRight /></el-icon>
        </router-link>
      </div>

      <div class="hero-visual" aria-hidden="true">
        <span class="hero-ring hero-ring-outer"></span>
        <span class="hero-ring hero-ring-inner"></span>
        <span class="hero-icon"><el-icon><Tools /></el-icon></span>
        <span class="orbit-dot orbit-dot-one"></span>
        <span class="orbit-dot orbit-dot-two"></span>
      </div>
    </section>

    <!-- 账号与系统状态 -->
    <section class="content-grid">
      <article class="panel profile-panel">
        <header class="panel-head">
          <span class="panel-icon"><el-icon><User /></el-icon></span>
          <div>
            <h3>账号信息</h3>
            <p>当前登录身份与基础资料</p>
          </div>
          <el-button class="edit-profile-btn" size="small" :icon="Edit" @click="openProfileDialog">
            编辑资料
          </el-button>
        </header>

        <div class="profile-main">
          <span class="avatar-lg">{{ auth.avatarText }}</span>
          <div class="profile-name">
            <h4>
              {{ auth.displayName }}
              <span class="role-tag" :class="`role-${auth.role.toLowerCase()}`">{{ auth.roleName }}</span>
            </h4>
            <p>{{ roleDescription }}</p>
          </div>
        </div>

        <dl class="profile-grid">
          <div
            v-for="item in profileItems"
            :key="item.label"
            class="profile-item"
            :class="{ 'is-wide': item.wide }"
          >
            <dt>{{ item.label }}</dt>
            <dd :title="item.value">{{ item.value }}</dd>
          </div>
        </dl>
      </article>

      <article class="panel system-panel">
        <header class="panel-head">
          <span class="panel-icon"><el-icon><Connection /></el-icon></span>
          <div>
            <h3>系统连接</h3>
            <p>前后端与数据库实时状态</p>
          </div>
        </header>

        <div class="system-list">
          <div class="system-row">
            <span class="row-label">后端服务</span>
            <span class="status-value" :class="backendClass">
              <i aria-hidden="true"></i>
              {{ backendLabel }}
            </span>
          </div>
          <div class="system-row">
            <span class="row-label">数据库连接</span>
            <span class="status-value" :class="databaseClass">
              <i aria-hidden="true"></i>
              {{ databaseLabel }}
            </span>
          </div>
          <div class="system-row">
            <span class="row-label">接口地址</span>
            <span class="row-value mono" :title="apiBaseLabel">{{ apiBaseLabel }}</span>
          </div>
          <div class="system-row">
            <span class="row-label">会话方式</span>
            <span class="row-value">Bearer Token</span>
          </div>
          <div class="system-row">
            <span class="row-label">最后检测</span>
            <span class="row-value">{{ health.checkedAt ? formatTime(health.checkedAt) : '—' }}</span>
          </div>
        </div>

        <p v-if="hasConnectionIssue" class="health-note">
          {{ health.message || '服务连接异常，请确认后端与数据库已启动后重试。' }}
        </p>

        <div class="system-foot">
          <span class="auto-check"><i aria-hidden="true"></i>每 30 秒自动检测</span>
          <el-button
            class="refresh-btn"
            :icon="Refresh"
            :loading="checkingHealth"
            @click="loadHealth"
          >
            重新检测
          </el-button>
        </div>
      </article>
    </section>

    <!-- 已上线功能 -->
    <section class="panel roadmap-panel">
      <header class="panel-head">
        <span class="panel-icon"><el-icon><Tickets /></el-icon></span>
        <div>
          <h3>已上线功能</h3>
          <p>围绕“报修—派单—维修—评价”的服务闭环</p>
        </div>
      </header>

      <div class="roadmap-grid">
        <article v-for="item in roadmap" :key="item.index" class="roadmap-item">
          <div class="roadmap-top">
            <span class="roadmap-icon"><el-icon><component :is="item.icon" /></el-icon></span>
            <span class="roadmap-index">{{ item.index }}</span>
          </div>
          <h4>{{ item.title }}</h4>
          <p>{{ item.description }}</p>
          <span class="roadmap-status">已上线</span>
        </article>
      </div>
    </section>

    <el-dialog v-model="profileDialog" title="编辑个人资料" width="480px">
      <el-form label-position="top">
        <el-form-item label="真实姓名">
          <el-input v-model.trim="profileForm.realName" maxlength="50" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="性别">
          <el-select v-model="profileForm.gender" style="width: 100%">
            <el-option label="未知" :value="0" />
            <el-option label="男" :value="1" />
            <el-option label="女" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model.trim="profileForm.phone" maxlength="20" placeholder="用于报修联系与身份核验" />
        </el-form-item>
        <el-form-item label="电子邮箱">
          <el-input v-model.trim="profileForm.email" maxlength="100" placeholder="选填，例如 name@campus.edu.cn" />
        </el-form-item>
        <template v-if="auth.role === 'STUDENT'">
          <el-form-item label="所在宿舍楼（报修时将自动默认带出）">
            <el-select
              v-model="profileForm.buildingName"
              clearable
              placeholder="选择所在宿舍楼"
              style="width: 100%"
              @change="onProfileBuildingChange"
            >
              <el-option v-for="b in dormBuildings" :key="b.id" :label="b.name" :value="b.name" />
            </el-select>
          </el-form-item>
          <el-form-item label="所在房间号">
            <el-select
              v-model="profileForm.roomNo"
              clearable
              placeholder="选择所在房间"
              style="width: 100%"
            >
              <el-option v-for="r in dormRooms" :key="r.id" :label="r.roomNo" :value="r.roomNo" />
            </el-select>
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="profileDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingProfile" @click="submitProfile">保存资料</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* ---------- 问候区 ---------- */
.welcome-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  animation: riseIn 0.5s cubic-bezier(0.2, 0.8, 0.2, 1) both;
}

.welcome-copy {
  min-width: 0;
}

.welcome-date {
  margin: 0 0 8px;
  font-size: 12px;
  color: #7f9296;
  letter-spacing: 0.02em;
}

.welcome-row h2 {
  margin: 0;
  font-size: clamp(1.75rem, 2.6vw, 2.3rem);
  font-weight: 700;
  line-height: 1.25;
  letter-spacing: -0.025em;
  color: var(--ink-900);
}

.welcome-sub {
  max-width: 660px;
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: #657a7f;
}

.role-card {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  gap: 3px;
  align-items: flex-end;
  padding: 10px 15px;
  background: #fff;
  border: 1px solid rgba(12, 42, 52, 0.07);
  border-radius: 14px;
  box-shadow: 0 8px 20px rgba(12, 42, 52, 0.035);
}

.role-card span {
  font-size: 11px;
  color: #8a9b9e;
}

.role-card strong {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink-900);
}

/* ---------- 主视觉卡片 ---------- */
.hero-card {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  min-height: 188px;
  padding: 28px 32px;
  overflow: hidden;
  color: #f7f1e3;
  background:
    radial-gradient(520px 280px at 92% 14%, rgba(42, 128, 127, 0.55) 0%, transparent 68%),
    linear-gradient(118deg, #103946 0%, #0d2c37 58%, #0b2731 100%);
  border-radius: 22px;
  box-shadow: 0 18px 40px rgba(12, 42, 52, 0.15);
  animation: riseIn 0.55s 0.06s cubic-bezier(0.2, 0.8, 0.2, 1) both;
}

.hero-card::before {
  position: absolute;
  inset: 0;
  content: '';
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 46px 46px;
  mask-image: linear-gradient(90deg, transparent, rgba(0, 0, 0, 0.65));
}

.hero-card::after {
  position: absolute;
  top: -120px;
  right: -60px;
  width: 280px;
  height: 280px;
  pointer-events: none;
  content: '';
  border: 1px solid rgba(247, 241, 227, 0.08);
  border-radius: 50%;
  box-shadow: 0 0 0 42px rgba(247, 241, 227, 0.025);
}

.hero-copy {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.hero-eyebrow {
  margin: 0 0 11px;
  font-family: var(--font-mono);
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.14em;
  color: var(--amber-500);
}

.hero-copy h3 {
  margin: 0;
  font-size: clamp(1.25rem, 1.8vw, 1.55rem);
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.01em;
  color: #fffaf0;
}

.hero-text {
  max-width: 640px;
  margin: 11px 0 0;
  font-size: 13.5px;
  line-height: 1.8;
  color: rgba(247, 241, 227, 0.65);
}

.hero-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
}

.hero-tags span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  font-size: 11.5px;
  color: rgba(247, 241, 227, 0.8);
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 8px;
}

.hero-tags .el-icon {
  font-size: 13px;
  color: var(--amber-500);
}

.hero-action {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 9px 15px;
  margin-top: 20px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-900);
  background: linear-gradient(135deg, #f8ca84 0%, #eaa844 100%);
  border-radius: 10px;
  box-shadow: 0 10px 22px rgba(0, 0, 0, 0.18);
  transition:
    transform 0.2s ease,
    filter 0.2s ease;
}

.hero-action:hover {
  filter: brightness(1.03);
  transform: translateY(-1px);
}

.hero-visual {
  position: relative;
  display: grid;
  flex: 0 0 184px;
  min-height: 148px;
  place-items: center;
}

.hero-ring {
  position: absolute;
  border-radius: 50%;
}

.hero-ring-outer {
  width: 148px;
  height: 148px;
  border: 1px solid rgba(247, 241, 227, 0.12);
}

.hero-ring-inner {
  width: 104px;
  height: 104px;
  border: 1px dashed rgba(242, 180, 90, 0.34);
  animation: slowSpin 26s linear infinite;
}

.hero-icon {
  position: relative;
  z-index: 1;
  display: grid;
  width: 68px;
  height: 68px;
  font-size: 31px;
  color: #0b2a34;
  background: linear-gradient(145deg, #f8ca84 0%, #eaa844 100%);
  border-radius: 21px;
  box-shadow: 0 16px 30px rgba(0, 0, 0, 0.24);
  transform: rotate(-6deg);
  place-items: center;
}

.orbit-dot {
  position: absolute;
  border-radius: 50%;
}

.orbit-dot-one {
  top: 4px;
  right: 28px;
  width: 8px;
  height: 8px;
  background: var(--amber-500);
  box-shadow: 0 0 0 5px rgba(242, 180, 90, 0.12);
}

.orbit-dot-two {
  bottom: 8px;
  left: 30px;
  width: 5px;
  height: 5px;
  background: rgba(255, 255, 255, 0.6);
}

/* ---------- 内容卡片 ---------- */
.content-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: 20px;
}

.panel {
  min-width: 0;
  padding: 24px;
  background: #fff;
  border: 1px solid rgba(12, 42, 52, 0.07);
  border-radius: 20px;
  box-shadow: 0 10px 30px rgba(12, 42, 52, 0.04);
  animation: riseIn 0.55s 0.12s cubic-bezier(0.2, 0.8, 0.2, 1) both;
}

.system-panel {
  animation-delay: 0.18s;
}

.roadmap-panel {
  animation-delay: 0.24s;
}

.panel-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}

.edit-profile-btn {
  margin-left: auto;
}

.panel-icon {
  display: grid;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  font-size: 19px;
  color: var(--teal-600);
  background: #edf5f3;
  border-radius: 12px;
  place-items: center;
}

.panel-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--ink-900);
}

.panel-head p {
  margin: 3px 0 0;
  font-size: 12px;
  color: #87989b;
}

/* 账号信息 */
.profile-main {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 20px;
  margin-bottom: 18px;
  border-bottom: 1px solid #edf1ef;
}

.avatar-lg {
  display: grid;
  flex: 0 0 auto;
  width: 56px;
  height: 56px;
  font-size: 22px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(145deg, #1c8b7f 0%, #0e5f56 100%);
  border-radius: 18px;
  box-shadow: 0 8px 16px rgba(14, 95, 86, 0.18);
  place-items: center;
}

.profile-name {
  min-width: 0;
}

.profile-name h4 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--ink-900);
}

.profile-name p {
  margin: 5px 0 0;
  font-size: 12.5px;
  color: #859699;
}

.role-tag {
  display: inline-flex;
  padding: 3px 8px;
  font-size: 11px;
  font-weight: 500;
  border-radius: 999px;
}

.role-tag.role-admin {
  color: #946213;
  background: #fbefdc;
}

.role-tag.role-student {
  color: #0f655c;
  background: #e3f2ee;
}

.role-tag.role-worker {
  color: #3e5c8d;
  background: #e8eef8;
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px 24px;
  margin: 0;
}

.profile-item {
  min-width: 0;
}

.profile-item.is-wide {
  grid-column: 1 / -1;
}

.profile-item dt {
  margin-bottom: 5px;
  font-size: 12px;
  color: #8a9b9e;
}

.profile-item dd {
  margin: 0;
  overflow: hidden;
  font-size: 14px;
  line-height: 1.5;
  color: #223d45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 系统连接 */
.system-list {
  display: flex;
  flex-direction: column;
}

.system-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  min-height: 44px;
  padding: 10px 0;
  border-bottom: 1px solid #edf1ef;
}

.row-label {
  flex: 0 0 auto;
  font-size: 12.5px;
  color: #849699;
}

.row-value {
  min-width: 0;
  overflow: hidden;
  font-size: 12.5px;
  color: #2d484f;
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-value.mono {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: #546b70;
}

.status-value {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
}

.status-value i,
.auto-check i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.status-value.is-ok {
  color: #187c62;
}

.status-value.is-ok i {
  background: var(--success);
  box-shadow: 0 0 0 3px rgba(30, 155, 117, 0.14);
}

.status-value.is-bad {
  color: #b44d3c;
}

.status-value.is-bad i {
  background: var(--danger);
  box-shadow: 0 0 0 3px rgba(213, 94, 72, 0.14);
}

.status-value.is-checking {
  color: #798b8e;
}

.status-value.is-checking i {
  background: #a8b5b6;
  animation: statusPulse 1.3s ease-in-out infinite;
}

.health-note {
  padding: 10px 12px;
  margin: 14px 0 0;
  font-size: 12px;
  line-height: 1.65;
  color: #a44a3a;
  background: #fdf3f0;
  border: 1px solid #f7ded7;
  border-radius: 10px;
}

.system-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 18px;
}

.auto-check {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 11.5px;
  color: #8c9c9f;
}

.auto-check i {
  background: var(--teal-500);
}

.refresh-btn {
  height: 34px;
  padding: 0 13px;
  font-size: 12.5px;
  color: #35545b;
  background: #f7faf9;
  border-color: #e0e9e5;
  border-radius: 10px;
}

.refresh-btn:hover {
  color: var(--teal-700);
  background: #eff7f5;
  border-color: #b9d4ce;
}

/* 后续路线 */
.roadmap-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.roadmap-item {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 16px;
  background: #f8faf9;
  border: 1px solid #eaf0ed;
  border-radius: 14px;
  transition:
    background 0.2s ease,
    border-color 0.2s ease;
}

.roadmap-item:hover {
  background: #f3f8f6;
  border-color: #d8e6e1;
}

.roadmap-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.roadmap-icon {
  display: grid;
  width: 36px;
  height: 36px;
  font-size: 17px;
  color: var(--teal-600);
  background: #fff;
  border: 1px solid #e5ede9;
  border-radius: 11px;
  box-shadow: 0 6px 12px rgba(12, 42, 52, 0.03);
  place-items: center;
}

.roadmap-index {
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.06em;
  color: #9cacae;
}

.roadmap-item h4 {
  margin: 0 0 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-900);
}

.roadmap-item p {
  flex: 1;
  margin: 0;
  font-size: 12.5px;
  line-height: 1.75;
  color: #788b8f;
}

.roadmap-status {
  align-self: flex-start;
  padding: 3px 8px;
  margin-top: 14px;
  font-size: 10.5px;
  font-weight: 600;
  color: #187c62;
  background: #eaf6f2;
  border: 1px solid #cfe6de;
  border-radius: 999px;
}

/* ---------- 动效 ---------- */
@keyframes riseIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes slowSpin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes statusPulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.35;
  }
}

/* ---------- 响应式 ---------- */
@media (max-width: 1160px) {
  .content-grid {
    grid-template-columns: 1fr;
  }

  .roadmap-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 860px) {
  .hero-card {
    padding: 24px;
  }

  .hero-visual {
    display: none;
  }

  .hero-ring-outer {
    width: 124px;
    height: 124px;
  }

  .hero-ring-inner {
    width: 86px;
    height: 86px;
  }

  .hero-icon {
    width: 58px;
    height: 58px;
    font-size: 26px;
    border-radius: 18px;
  }
}

@media (max-width: 720px) {
  .welcome-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
  }

  .role-card {
    flex-direction: row;
    align-items: center;
    gap: 8px;
    padding: 8px 12px;
  }

  .hero-card {
    padding: 22px;
  }
}

@media (max-width: 560px) {
  .dashboard {
    gap: 16px;
  }

  .panel {
    padding: 19px;
    border-radius: 18px;
  }

  .profile-grid {
    grid-template-columns: 1fr;
    gap: 14px;
  }

  .profile-item.is-wide {
    grid-column: auto;
  }

  .roadmap-grid {
    grid-template-columns: 1fr;
  }

  .hero-tags {
    gap: 6px;
  }

  .hero-text {
    font-size: 13px;
  }

  .system-row {
    gap: 10px;
  }
}
</style>
