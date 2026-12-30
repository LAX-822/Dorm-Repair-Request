<!--
  【代码分类】前端界面与交互实现（业务视图）—— 成员 4 负责
  【核心功能】登录、学生自助注册、找回密码三合一入口页；集成实时健康状态绿灯徽标、
  演示账号一键填入与注册宿舍楼/房间二级联动。
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, DataLine, Lock, Tools, User } from '@element-plus/icons-vue'

import BrandMark from '@/components/BrandMark.vue'
import { registerStudent, requestPasswordRecovery } from '@/api/auth'
import { getBuildings, getRooms } from '@/api/repairs'
import { getHealth } from '@/api/system'
import { useAuthStore } from '@/stores/auth'
import { resolveSafeRedirect } from '@/utils/redirect'

const REMEMBER_KEY = 'dorm_repair_remember_username'

const demoAccounts = [
  { role: 'ADMIN', roleClass: 'admin', label: '管理员', name: '张老师', username: 'admin', password: 'admin123' },
  { role: 'STUDENT', roleClass: 'student', label: '学生', name: '林晓雨', username: '20241001', password: '123456' },
  { role: 'WORKER', roleClass: 'worker', label: '维修员', name: '周师傅', username: 'W1001', password: '123456' },
]

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref(null)
const form = reactive({
  username: '',
  password: '',
})
const registrationForm = reactive({
  realName: '',
  phone: '',
  buildingName: '',
  roomNo: '',
})
const regBuildings = ref([])
const regRooms = ref([])
const registering = ref(false)
const recovering = ref(false)
const rememberMe = ref(false)
const submitting = ref(false)

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const backendStatus = ref('checking')
const checkingBackend = ref(false)
let healthTimer = null

const statusLabel = computed(() => {
  if (backendStatus.value === 'online') return '服务运行正常'
  if (backendStatus.value === 'degraded') return '数据库连接异常 · 点击重试'
  if (backendStatus.value === 'offline') return '服务暂未连接 · 点击重试'
  return '正在检测服务…'
})

const statusTitle = computed(() => {
  if (backendStatus.value === 'online') return '后端服务与数据库连接正常，点击可重新检测'
  if (backendStatus.value === 'degraded') return '后端在线，但数据库连接异常；请检查本地 MySQL 是否已启动'
  if (backendStatus.value === 'offline') return '无法连接后端服务，请确认后端已启动后重试'
  return '正在检测后端服务状态'
})

async function checkBackend() {
  if (checkingBackend.value) return
  checkingBackend.value = true
  try {
    const response = await getHealth()
    const data = response?.data
    backendStatus.value = data?.status === 'UP' && data?.database === 'UP' ? 'online' : 'offline'
  } catch (error) {
    // 后端在线但数据库异常时会返回 503，并在 data 中保留服务标识
    const payload = error.response?.data?.data
    backendStatus.value = payload?.service === 'dorm-repair-api' ? 'degraded' : 'offline'
  } finally {
    checkingBackend.value = false
  }
}

function fillDemo(account) {
  switchMode('login')
  form.username = account.username
  form.password = account.password
  formRef.value?.clearValidate()
}

async function handleLogin() {
  if (submitting.value) return

  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const username = form.username.trim()
    const loginData = await auth.login({ username, password: form.password })

    try {
      if (rememberMe.value) {
        window.localStorage.setItem(REMEMBER_KEY, username)
      } else {
        window.localStorage.removeItem(REMEMBER_KEY)
      }
    } catch {
      // 忽略浏览器存储异常，不影响登录流程
    }

    ElMessage.success(`欢迎回来，${loginData.user.realName}`)
    await router.replace(resolveSafeRedirect(route.query.redirect))
  } catch (error) {
    ElMessage.error(error.message || '登录失败，请稍后重试')
    checkBackend()
  } finally {
    submitting.value = false
  }
}

async function handleRegister() {
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!registrationForm.realName.trim()) {
    ElMessage.warning('请输入真实姓名')
    return
  }

  if (form.password.length < 6 || form.password.length > 72) {
    ElMessage.warning('注册密码长度需要为 6 到 72 位')
    return
  }

  submitting.value = true
  try {
    await registerStudent({
      username: form.username.trim(),
      password: form.password,
      realName: registrationForm.realName.trim(),
      phone: registrationForm.phone.trim(),
      buildingName: registrationForm.buildingName.trim(),
      roomNo: registrationForm.roomNo.trim(),
    })
    const loginData = await auth.login({ username: form.username.trim(), password: form.password })
    ElMessage.success(`注册成功，欢迎加入 DormCare，${loginData.user.realName}`)
    await router.replace(resolveSafeRedirect(route.query.redirect))
  } catch (error) {
    ElMessage.error(error.message || '注册失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

async function handlePasswordRecovery() {
  if (submitting.value) return
  if (!form.username.trim() || !registrationForm.realName.trim() || !registrationForm.phone.trim()) {
    ElMessage.warning('请填写学号、真实姓名和注册手机号')
    return
  }
  submitting.value = true
  try {
    await requestPasswordRecovery({
      username: form.username.trim(),
      realName: registrationForm.realName.trim(),
      phone: registrationForm.phone.trim(),
    })
    ElMessage.success('找回申请已提交，请联系管理员核验身份并重置密码')
    switchMode('login')
  } catch (error) {
    ElMessage.error(error.message || '找回申请提交失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

async function loadRegisterBuildings() {
  try {
    const response = await getBuildings()
    regBuildings.value = response?.data || []
  } catch {
    regBuildings.value = []
  }
}

async function onRegisterBuildingChange(buildingName) {
  registrationForm.roomNo = ''
  const matched = regBuildings.value.find((item) => item.name === buildingName)
  if (!matched) {
    regRooms.value = []
    return
  }
  try {
    const response = await getRooms(matched.id)
    regRooms.value = response?.data || []
  } catch {
    regRooms.value = []
  }
}

function switchMode(mode) {
  registering.value = mode === 'register'
  recovering.value = mode === 'recover'
  form.password = ''
  registrationForm.realName = ''
  registrationForm.phone = ''
  registrationForm.buildingName = ''
  registrationForm.roomNo = ''
  regRooms.value = []
  formRef.value?.clearValidate()
  if (mode === 'register') {
    loadRegisterBuildings()
  }
}

onMounted(() => {
  try {
    const savedUsername = window.localStorage.getItem(REMEMBER_KEY)
    if (savedUsername) {
      form.username = savedUsername
      rememberMe.value = true
    }
  } catch {
    // 忽略浏览器存储异常
  }

  if (route.query.expired === '1') {
    ElMessage.warning('登录状态已过期，请重新登录')
    const query = { ...route.query }
    delete query.expired
    router.replace({ name: 'login', query })
  }

  checkBackend()
  healthTimer = window.setInterval(checkBackend, 30000)
})

onBeforeUnmount(() => {
  if (healthTimer) window.clearInterval(healthTimer)
})
</script>

<template>
  <div class="login-page">
    <!-- 品牌视觉区 -->
    <section class="brand-panel">
      <header class="brand-header">
        <BrandMark :size="46" />
        <div class="brand-wordmark">
          <strong>DormCare</strong>
          <span>学生宿舍报修系统</span>
        </div>
      </header>

      <div class="brand-copy">
        <p class="eyebrow">SMART CAMPUS · DORM SERVICE</p>
        <h1>让每一次报修，<br /><span>都有回应。</span></h1>
        <p class="brand-sub">
          从提交到完工，全程留痕。让学生住得安心，让维修响应更快，让宿舍服务更有温度。
        </p>
      </div>

      <div class="brand-art">
        <svg
          viewBox="0 0 580 310"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          aria-hidden="true"
          focusable="false"
        >
          <defs>
            <radialGradient id="login-sun-glow" cx="50%" cy="50%" r="50%">
              <stop offset="0%" stop-color="#F2B45A" stop-opacity="0.38" />
              <stop offset="100%" stop-color="#F2B45A" stop-opacity="0" />
            </radialGradient>
            <linearGradient id="login-building-fill" x1="280" y1="77" x2="280" y2="249" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stop-color="#17505D" />
              <stop offset="100%" stop-color="#0B2832" />
            </linearGradient>
            <linearGradient id="login-window-warm" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#FFDFA8" />
              <stop offset="100%" stop-color="#F2B45A" />
            </linearGradient>
          </defs>

          <!-- 光晕与星点 -->
          <circle cx="494" cy="64" r="116" fill="url(#login-sun-glow)" />
          <circle cx="76" cy="72" r="2" fill="#F7F1E3" fill-opacity="0.55" />
          <circle cx="112" cy="36" r="1.4" fill="#F7F1E3" fill-opacity="0.4" />
          <circle cx="430" cy="38" r="1.6" fill="#F7F1E3" fill-opacity="0.45" />
          <circle cx="550" cy="126" r="1.5" fill="#F7F1E3" fill-opacity="0.32" />
          <circle cx="44" cy="138" r="1.2" fill="#F7F1E3" fill-opacity="0.3" />
          <path d="M132 60h10M137 55v10" stroke="#F7F1E3" stroke-opacity="0.28" stroke-linecap="round" />
          <path d="M546 30h8M550 26v8" stroke="#F7F1E3" stroke-opacity="0.24" stroke-linecap="round" />

          <!-- 地面投影 -->
          <ellipse cx="284" cy="255" rx="226" ry="14" fill="#04161C" fill-opacity="0.42" />

          <!-- 报修路线 -->
          <path
            d="M332 235C402 243 452 194 478 108"
            stroke="#F2B45A"
            stroke-opacity="0.62"
            stroke-width="2"
            stroke-dasharray="2 9"
            stroke-linecap="round"
          />
          <circle cx="388" cy="230" r="3" fill="#F2B45A" />
          <path d="M388 230v9" stroke="#F2B45A" stroke-opacity="0.7" stroke-width="1.4" stroke-linecap="round" />

          <!-- 左翼楼 -->
          <path d="M100 138 106 128h80l6 10Z" fill="#1B5260" stroke="#F7F1E3" stroke-opacity="0.22" stroke-width="1.4" stroke-linejoin="round" />
          <rect x="104" y="138" width="84" height="111" rx="2" fill="#0F3441" stroke="#F7F1E3" stroke-opacity="0.2" stroke-width="1.4" />
          <g>
            <rect x="122" y="154" width="20" height="18" rx="3" fill="url(#login-window-warm)" fill-opacity="0.88" />
            <rect x="152" y="154" width="20" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="122" y="184" width="20" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="152" y="184" width="20" height="18" rx="3" fill="url(#login-window-warm)" fill-opacity="0.68" />
            <rect x="122" y="214" width="20" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="152" y="214" width="20" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
          </g>

          <!-- 右翼楼 -->
          <path d="M368 119 374 109h86l7 10Z" fill="#1B5260" stroke="#F7F1E3" stroke-opacity="0.22" stroke-width="1.4" stroke-linejoin="round" />
          <rect x="372" y="119" width="90" height="130" rx="2" fill="#0F3441" stroke="#F7F1E3" stroke-opacity="0.2" stroke-width="1.4" />
          <g>
            <rect x="392" y="137" width="22" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="424" y="137" width="22" height="18" rx="3" fill="url(#login-window-warm)" fill-opacity="0.8" />
            <rect x="392" y="171" width="22" height="18" rx="3" fill="url(#login-window-warm)" fill-opacity="0.7" />
            <rect x="424" y="171" width="22" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="392" y="205" width="22" height="18" rx="3" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.16" />
            <rect x="424" y="205" width="22" height="18" rx="3" fill="url(#login-window-warm)" fill-opacity="0.74" />
          </g>

          <!-- 主楼 -->
          <path d="M165 77 186 55h188l21 22Z" fill="#1D5664" stroke="#F7F1E3" stroke-opacity="0.38" stroke-width="1.5" stroke-linejoin="round" />
          <path d="M186 55h188" stroke="#F7F1E3" stroke-opacity="0.38" stroke-width="1.5" stroke-linecap="round" />
          <rect x="186" y="77" width="188" height="172" rx="3" fill="url(#login-building-fill)" stroke="#F7F1E3" stroke-opacity="0.32" stroke-width="1.5" />

          <!-- 主楼窗户：第一排 -->
          <g>
            <rect x="203" y="97" width="38" height="28" rx="4" fill="url(#login-window-warm)" />
            <rect x="261" y="97" width="38" height="28" rx="4" fill="url(#login-window-warm)" fill-opacity="0.82" />
            <rect x="319" y="97" width="38" height="28" rx="4" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.18" />
            <path d="M222 100v22M206 111h32M280 100v22M264 111h32" stroke="#0B2731" stroke-opacity="0.35" stroke-width="1.3" />
          </g>
          <!-- 主楼窗户：第二排 -->
          <g>
            <rect x="203" y="139" width="38" height="28" rx="4" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.18" />
            <rect x="261" y="139" width="38" height="28" rx="4" fill="url(#login-window-warm)" fill-opacity="0.86" />
            <rect x="319" y="139" width="38" height="28" rx="4" fill="url(#login-window-warm)" fill-opacity="0.7" />
            <path d="M280 142v22M264 153h32M338 142v22M322 153h32" stroke="#0B2731" stroke-opacity="0.35" stroke-width="1.3" />
          </g>
          <!-- 主楼窗户：第三排 -->
          <g>
            <rect x="203" y="181" width="38" height="28" rx="4" fill="url(#login-window-warm)" fill-opacity="0.78" />
            <rect x="319" y="181" width="38" height="28" rx="4" fill="#0B2B36" stroke="#F7F1E3" stroke-opacity="0.18" />
            <path d="M222 184v22M206 195h32" stroke="#0B2731" stroke-opacity="0.35" stroke-width="1.3" />
          </g>

          <!-- 单元门与台阶 -->
          <path d="M255 249V208a25 25 0 0 1 50 0v41Z" fill="#0A252F" stroke="#F7F1E3" stroke-opacity="0.4" stroke-width="1.5" />
          <rect x="270" y="210" width="20" height="22" rx="6" fill="url(#login-window-warm)" fill-opacity="0.9" />
          <circle cx="296" cy="230" r="1.8" fill="#F2B45A" />
          <path d="M243 249h74" stroke="#F7F1E3" stroke-opacity="0.38" stroke-width="1.5" stroke-linecap="round" />
          <path d="M237 255h86" stroke="#F7F1E3" stroke-opacity="0.15" stroke-width="1.4" stroke-linecap="round" />

          <!-- 灌木点缀 -->
          <g fill="#1A5754" fill-opacity="0.82">
            <circle cx="156" cy="246" r="8" />
            <circle cx="167" cy="249" r="6" />
            <circle cx="410" cy="247" r="7" />
            <circle cx="421" cy="250" r="5" />
          </g>

          <!-- 维修徽章 -->
          <g class="badge-float">
            <g transform="translate(494 64)">
              <circle r="49" stroke="#F7F1E3" stroke-opacity="0.13" stroke-width="1.4" stroke-dasharray="2 7" />
              <circle r="34" fill="#0B2731" stroke="#F2B45A" stroke-width="1.8" />
              <g
                transform="translate(-14 -14) scale(1.16)"
                stroke="#F2B45A"
                stroke-width="1.7"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path
                  d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"
                />
              </g>
              <circle cx="25" cy="-26" r="9.5" fill="#F2B45A" stroke="#0B2731" stroke-width="2" />
              <path d="m20.8 -26 2.9 2.9 5.4-5.6" stroke="#0B2731" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" />
            </g>
          </g>
        </svg>
      </div>

      <ul class="brand-features">
        <li>
          <span class="feature-icon"><el-icon><User /></el-icon></span>
          <div>
            <strong>学生端</strong>
            <small>一键报修 · 进度可查</small>
          </div>
        </li>
        <li>
          <span class="feature-icon"><el-icon><Tools /></el-icon></span>
          <div>
            <strong>维修端</strong>
            <small>工单响应 · 处理留痕</small>
          </div>
        </li>
        <li>
          <span class="feature-icon"><el-icon><DataLine /></el-icon></span>
          <div>
            <strong>管理端</strong>
            <small>统一调度 · 数据总览</small>
          </div>
        </li>
      </ul>

      <footer class="brand-foot">
        <span>© 2026 DormCare · 学生宿舍报修系统</span>
        <span>SMART CAMPUS · 2026</span>
      </footer>
    </section>

    <!-- 登录表单区 -->
    <main class="form-panel">
      <div class="login-container">
        <div class="mobile-brand">
          <BrandMark :size="42" />
          <div>
            <strong>DormCare</strong>
            <span>学生宿舍报修系统</span>
          </div>
        </div>

        <div class="login-card">
          <div class="card-head">
            <button
              type="button"
              class="status-pill"
              :class="backendStatus"
              :title="statusTitle"
              :aria-label="statusTitle"
              @click="checkBackend"
            >
              <span class="dot" aria-hidden="true"></span>
              <span>{{ statusLabel }}</span>
            </button>
            <h2>{{ registering ? '创建学生账号' : recovering ? '申请找回密码' : '欢迎回来' }}</h2>
            <p>{{ registering ? '注册后即可提交报修并跟踪处理进度' : recovering ? '提交账号与注册信息，由管理员核验后重置' : '登录后进入宿舍报修工作台' }}</p>
          </div>

          <el-form
            ref="formRef"
            class="login-form"
            :model="form"
            :rules="rules"
            label-position="top"
            hide-required-asterisk
          >
            <el-form-item label="账号" prop="username">
              <el-input
                v-model.trim="form.username"
                :placeholder="registering || recovering ? '请输入学号' : '学号 / 工号 / 管理员账号'"
                autocomplete="username"
                :prefix-icon="User"
                clearable
                @keyup.enter="registering ? handleRegister() : recovering ? handlePasswordRecovery() : handleLogin()"
              />
            </el-form-item>

            <el-form-item v-if="!recovering" label="密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                :placeholder="registering ? '6 到 72 位' : '请输入登录密码'"
                :autocomplete="registering ? 'new-password' : 'current-password'"
                :prefix-icon="Lock"
                show-password
                @keyup.enter="registering ? handleRegister() : handleLogin()"
              />
            </el-form-item>

            <template v-if="registering || recovering">
              <el-form-item label="真实姓名">
                <el-input v-model.trim="registrationForm.realName" placeholder="请输入真实姓名" />
              </el-form-item>
              <el-form-item :label="recovering ? '注册手机号' : '手机号（选填）'">
                <el-input v-model.trim="registrationForm.phone" :placeholder="recovering ? '用于管理员核验身份' : '便于维修人员联系'" />
              </el-form-item>
              <div v-if="registering" class="registration-location">
                <el-form-item label="宿舍楼（选填）">
                  <el-select
                    v-if="regBuildings.length"
                    v-model="registrationForm.buildingName"
                    clearable
                    filterable
                    placeholder="选择宿舍楼"
                    style="width: 100%"
                    @change="onRegisterBuildingChange"
                  >
                    <el-option v-for="b in regBuildings" :key="b.id" :label="b.name" :value="b.name" />
                  </el-select>
                  <el-input v-else v-model.trim="registrationForm.buildingName" placeholder="如：1号楼" />
                </el-form-item>
                <el-form-item label="房间号（选填）">
                  <el-select
                    v-if="regBuildings.length"
                    v-model="registrationForm.roomNo"
                    clearable
                    filterable
                    placeholder="选择房间"
                    style="width: 100%"
                  >
                    <el-option v-for="r in regRooms" :key="r.id" :label="r.roomNo" :value="r.roomNo" />
                  </el-select>
                  <el-input v-else v-model.trim="registrationForm.roomNo" placeholder="如：203" />
                </el-form-item>
              </div>
            </template>

            <div v-if="!registering && !recovering" class="form-options">
              <el-checkbox v-model="rememberMe">记住账号</el-checkbox>
              <el-button link type="primary" class="form-hint" @click="switchMode('recover')">忘记密码？</el-button>
            </div>

            <el-button
              class="submit-btn"
              type="primary"
              :loading="submitting"
              @click="registering ? handleRegister() : recovering ? handlePasswordRecovery() : handleLogin()"
            >
              <span>{{ submitting ? (registering ? '正在注册…' : recovering ? '正在提交…' : '正在登录…') : (registering ? '注册并登录' : recovering ? '提交找回申请' : '登录') }}</span>
              <el-icon v-if="!submitting" class="submit-arrow"><ArrowRight /></el-icon>
            </el-button>
          </el-form>

          <div v-if="recovering" class="register-switch">
            <el-button link type="primary" @click="switchMode('login')">返回登录</el-button>
          </div>
          <div v-else class="register-switch">
            {{ registering ? '已经有账号？' : '还没有学生账号？' }}
            <el-button link type="primary" @click="switchMode(registering ? 'login' : 'register')">
              {{ registering ? '返回登录' : '立即注册' }}
            </el-button>
          </div>

          <div v-if="!registering" class="demo-block">
            <div class="demo-head">
              <span>演示账号</span>
              <small>点击卡片即可填入</small>
            </div>
            <div class="demo-grid">
              <button
                v-for="account in demoAccounts"
                :key="account.username"
                type="button"
                class="demo-card"
                :aria-label="`填入${account.label}演示账号 ${account.username}`"
                @click="fillDemo(account)"
              >
                <span class="role-badge" :class="account.roleClass">{{ account.label }}</span>
                <span class="demo-name">{{ account.name }}</span>
                <span class="demo-account">{{ account.username }} / {{ account.password }}</span>
              </button>
            </div>
          </div>

          <p class="login-note">仅限校内使用 · 请妥善保管账号密码</p>
        </div>
      </div>
    </main>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  min-height: 100vh;
  background: var(--paper);
}

/* ---------- 品牌区 ---------- */
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  padding: clamp(28px, 3.6vw, 54px) clamp(28px, 4vw, 64px);
  overflow: hidden;
  color: #f7f1e3;
  background:
    radial-gradient(900px 500px at 88% -8%, rgba(40, 118, 121, 0.6) 0%, transparent 58%),
    linear-gradient(145deg, #0b2a34 0%, #0e333e 46%, #081f28 100%);
}

.brand-panel::before {
  position: absolute;
  inset: 0;
  z-index: 0;
  content: '';
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 68px 68px;
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.9), transparent 82%);
}

.brand-panel::after {
  position: absolute;
  right: -170px;
  bottom: -210px;
  z-index: 0;
  width: 520px;
  height: 520px;
  content: '';
  pointer-events: none;
  border: 1px solid rgba(242, 180, 90, 0.16);
  border-radius: 50%;
  box-shadow:
    0 0 0 58px rgba(242, 180, 90, 0.035),
    0 0 0 118px rgba(242, 180, 90, 0.025);
}

.brand-header,
.brand-copy,
.brand-art,
.brand-features,
.brand-foot {
  position: relative;
  z-index: 1;
}

.brand-header {
  display: flex;
  align-items: center;
  gap: 13px;
}

.brand-wordmark {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-wordmark strong {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.01em;
  color: #fffaf0;
}

.brand-wordmark span {
  margin-top: 3px;
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0.16em;
  color: rgba(247, 241, 227, 0.55);
}

.brand-copy {
  max-width: 560px;
  margin-top: clamp(34px, 7vh, 84px);
}

.eyebrow {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 18px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.22em;
  color: var(--amber-500);
}

.eyebrow::before {
  width: 26px;
  height: 1px;
  content: '';
  background: var(--amber-500);
}

.brand-copy h1 {
  margin: 0;
  font-size: clamp(2.35rem, 3.55vw, 3.55rem);
  font-weight: 700;
  line-height: 1.17;
  letter-spacing: -0.02em;
  color: #fffaf0;
}

.brand-copy h1 span {
  display: inline-block;
  color: var(--amber-500);
}

.brand-sub {
  max-width: 420px;
  margin: 22px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: rgba(247, 241, 227, 0.66);
}

.brand-art {
  margin-top: 10px;
}

.brand-art svg {
  display: block;
  width: min(100%, 480px);
  height: auto;
  margin-left: -14px;
  filter: drop-shadow(0 24px 36px rgba(2, 13, 18, 0.28));
}

.badge-float {
  animation: badgeFloat 5.5s ease-in-out infinite;
}

.brand-features {
  display: flex;
  flex-wrap: wrap;
  gap: 16px 30px;
  padding: 0;
  margin: 20px 0 0;
  list-style: none;
}

.brand-features li {
  display: flex;
  align-items: flex-start;
  gap: 11px;
}

.feature-icon {
  display: grid;
  flex: 0 0 auto;
  width: 36px;
  height: 36px;
  font-size: 17px;
  color: var(--amber-500);
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 11px;
  place-items: center;
}

.brand-features strong {
  display: block;
  margin-bottom: 2px;
  font-size: 13px;
  font-weight: 600;
  color: #fffaf0;
}

.brand-features small {
  font-size: 11.5px;
  color: rgba(247, 241, 227, 0.52);
}

.brand-foot {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 10px 20px;
  padding-top: 18px;
  margin-top: auto;
  font-size: 11px;
  letter-spacing: 0.04em;
  color: rgba(247, 241, 227, 0.38);
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

/* ---------- 表单区 ---------- */
.form-panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 36px clamp(22px, 5vw, 76px);
  overflow: hidden;
  background:
    radial-gradient(circle at 100% 0%, rgba(242, 180, 90, 0.16) 0%, transparent 34%),
    radial-gradient(circle at 0% 100%, rgba(20, 122, 110, 0.09) 0%, transparent 32%),
    var(--paper);
}

.form-panel::before,
.form-panel::after {
  position: absolute;
  content: '';
  pointer-events: none;
  border: 1px solid rgba(12, 42, 52, 0.06);
  border-radius: 50%;
}

.form-panel::before {
  right: -220px;
  bottom: -220px;
  width: 460px;
  height: 460px;
}

.form-panel::after {
  top: -180px;
  left: -160px;
  width: 340px;
  height: 340px;
}

.login-container {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 464px;
}

.mobile-brand {
  display: none;
}

.login-card {
  width: 100%;
}

.card-head h2 {
  margin: 22px 0 8px;
  font-size: clamp(2rem, 2.6vw, 2.5rem);
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: -0.025em;
  color: var(--ink-900);
}

.card-head p {
  margin: 0;
  font-size: 14px;
  color: var(--text-muted);
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 12px;
  font-size: 12px;
  color: #5d7277;
  background: rgba(255, 255, 255, 0.62);
  border: 1px solid #dfe7e3;
  border-radius: 999px;
  transition:
    border-color 0.2s ease,
    background 0.2s ease;
}

.status-pill:hover {
  background: #fff;
  border-color: #c9d8d3;
}

.status-pill .dot {
  width: 7px;
  height: 7px;
  background: #aab6b7;
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(170, 182, 183, 0.16);
}

.status-pill.checking .dot {
  animation: statusPulse 1.3s ease-in-out infinite;
}

.status-pill.online .dot {
  background: var(--success);
  box-shadow: 0 0 0 3px rgba(30, 155, 117, 0.14);
}

.status-pill.offline .dot {
  background: var(--danger);
  box-shadow: 0 0 0 3px rgba(213, 94, 72, 0.14);
}

.status-pill.offline {
  color: #9a4b3d;
}

.status-pill.degraded {
  color: #946213;
}

.status-pill.degraded .dot {
  background: var(--el-color-warning);
  box-shadow: 0 0 0 3px rgba(217, 154, 61, 0.16);
}

.login-form {
  margin-top: 30px;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 21px;
}

.login-form :deep(.el-form-item__label) {
  padding: 0;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.3;
  color: #2f4a52;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 50px;
  padding: 4px 14px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 0 0 1px #dde6e1 inset;
  transition:
    box-shadow 0.2s ease,
    background 0.2s ease;
}

.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #c4d4cf inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1.5px var(--teal-600) inset,
    0 0 0 4px rgba(20, 122, 110, 0.1);
}

.login-form :deep(.el-input__inner) {
  font-size: 15px;
  color: var(--ink-900);
}

.login-form :deep(.el-input__inner::placeholder) {
  color: #9ba9aa;
}

.login-form :deep(.el-input__prefix) {
  margin-right: 4px;
  font-size: 17px;
  color: #8d9d9f;
}

.login-form :deep(.el-form-item__error) {
  padding-top: 5px;
  font-size: 12px;
}

.form-options {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  margin: -3px 0 24px;
}

.form-options :deep(.el-checkbox__label) {
  font-size: 13px;
  color: #586e72;
}

.form-hint {
  font-size: 12px;
  color: #687c80;
}

.registration-location {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.register-switch {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 14px;
  color: #687c80;
  font-size: 13px;
}

.submit-btn {
  width: 100%;
  height: 50px;
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.04em;
  border: none;
  border-radius: 12px;
  background: linear-gradient(135deg, #157c70 0%, #0f655c 100%);
  box-shadow: 0 14px 26px rgba(15, 101, 92, 0.2);
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease,
    filter 0.2s ease;
}

.submit-btn:hover,
.submit-btn:focus-visible {
  background: linear-gradient(135deg, #178678 0%, #116e64 100%);
  filter: brightness(1.02);
  box-shadow: 0 17px 30px rgba(15, 101, 92, 0.25);
  transform: translateY(-1px);
}

.submit-btn:active {
  transform: translateY(0);
  box-shadow: 0 10px 18px rgba(15, 101, 92, 0.18);
}

.submit-btn:focus-visible {
  outline: 2px solid var(--teal-500);
  outline-offset: 3px;
}

.submit-btn :deep(span) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}

.submit-arrow {
  font-size: 16px;
  transition: transform 0.2s ease;
}

.submit-btn:hover .submit-arrow {
  transform: translateX(3px);
}

.demo-block {
  padding-top: 22px;
  margin-top: 28px;
  border-top: 1px dashed #d6dfda;
}

.demo-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.demo-head span {
  font-size: 13px;
  font-weight: 600;
  color: #2f4a52;
}

.demo-head small {
  font-size: 11.5px;
  color: #7e9093;
}

.demo-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 9px;
}

.demo-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  min-width: 0;
  padding: 11px 11px 10px;
  text-align: left;
  background: #fff;
  border: 1px solid #e1e8e4;
  border-radius: 12px;
  transition:
    transform 0.2s ease,
    border-color 0.2s ease,
    box-shadow 0.2s ease;
}

.demo-card:hover {
  border-color: #a9c8c2;
  box-shadow: 0 9px 20px rgba(12, 42, 52, 0.07);
  transform: translateY(-2px);
}

.demo-card:active {
  transform: translateY(0);
}

.role-badge {
  display: inline-flex;
  padding: 3px 8px;
  margin-bottom: 8px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.35;
  border-radius: 999px;
}

.role-badge.admin {
  color: #946213;
  background: #fbefdc;
}

.role-badge.student {
  color: #0f655c;
  background: #e3f2ee;
}

.role-badge.worker {
  color: #3e5c8d;
  background: #e8eef8;
}

.demo-name {
  margin-bottom: 3px;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-900);
}

.demo-account {
  font-family: var(--font-mono);
  font-size: 10.5px;
  line-height: 1.55;
  color: #7a8c90;
  overflow-wrap: anywhere;
}

.login-note {
  margin: 22px 0 0;
  font-size: 11.5px;
  text-align: center;
  color: #829497;
}

@keyframes badgeFloat {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-7px);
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
@media (max-height: 820px) and (min-width: 1025px) {
  .brand-copy {
    margin-top: 34px;
  }

  .brand-art svg {
    width: min(100%, 400px);
  }

  .brand-features {
    display: none;
  }
}

@media (max-width: 1024px) {
  .login-page {
    display: block;
  }

  .brand-panel {
    display: none;
  }

  .form-panel {
    align-items: flex-start;
    min-height: 100vh;
    padding: 28px 20px 40px;
  }

  .login-container {
    max-width: 480px;
    margin: 0 auto;
  }

  .mobile-brand {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 26px;
  }

  .mobile-brand strong {
    display: block;
    font-size: 19px;
    font-weight: 700;
    line-height: 1.2;
    color: var(--ink-900);
  }

  .mobile-brand span {
    display: block;
    margin-top: 2px;
    font-size: 11.5px;
    letter-spacing: 0.08em;
    color: var(--text-muted);
  }

  .login-card {
    padding: 28px 24px 22px;
    background: #fff;
    border: 1px solid rgba(12, 42, 52, 0.06);
    border-radius: 24px;
    box-shadow: 0 24px 60px rgba(12, 42, 52, 0.08);
  }

  .card-head h2 {
    margin-top: 20px;
  }

  .demo-block {
    margin-top: 24px;
  }
}

@media (max-width: 480px) {
  .form-panel {
    padding: 22px 16px 32px;
  }

  .login-card {
    padding: 24px 18px 20px;
    border-radius: 20px;
  }

  .demo-grid {
    gap: 7px;
  }

  .demo-card {
    padding: 10px 8px 9px;
  }

  .demo-account {
    font-size: 10px;
  }

  .role-badge {
    padding: 3px 7px;
    font-size: 10px;
  }

  .form-hint {
    font-size: 11.5px;
  }

  .registration-location {
    grid-template-columns: 1fr;
    gap: 0;
  }
}
</style>
