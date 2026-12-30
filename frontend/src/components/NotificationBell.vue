<!--
  【代码分类】前端界面与交互实现（通用组件）—— 成员 4 负责
  【核心功能】顶部站内通知铃铛组件：定时轮询未读数、弹出通知抽屉、单条/一键全部已读及点击直达对应工单详情。
-->
<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell } from '@element-plus/icons-vue'
import {
  getNotifications,
  getUnreadNotificationCount,
  markAllNotificationsRead,
  markNotificationRead,
} from '@/api/notifications'
import { formatDateTime } from '@/utils/format'

const router = useRouter()
const visible = ref(false)
const loading = ref(false)
const notifications = ref([])
const unreadCount = ref(0)
let refreshTimer

async function refresh({ silent = false } = {}) {
  if (loading.value) return
  loading.value = true
  try {
    const [listResponse, countResponse] = await Promise.all([
      getNotifications(50),
      getUnreadNotificationCount(),
    ])
    notifications.value = listResponse.data || []
    unreadCount.value = countResponse.data || 0
  } catch (error) {
    if (!silent) {
      ElMessage.error(error?.message || '通知加载失败')
    }
  } finally {
    loading.value = false
  }
}

async function markAllRead() {
  if (!unreadCount.value) return
  try {
    await markAllNotificationsRead()
    for (const item of notifications.value) {
      item.isRead = 1
    }
    unreadCount.value = 0
    ElMessage.success('全部通知已标记为已读')
  } catch (error) {
    ElMessage.error(error?.message || '操作失败')
  }
}

async function openNotification(item) {
  if (Number(item.isRead) !== 1) {
    try {
      await markNotificationRead(item.id)
      item.isRead = 1
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    } catch (error) {
      ElMessage.error(error?.message || '通知状态更新失败')
      return
    }
  }
  visible.value = false
  if (item.orderId) {
    await router.push({ name: 'repairs', query: { orderId: String(item.orderId) } })
  } else if (item.type === 'PASSWORD_RECOVERY') {
    await router.push({ name: 'admin', query: { tab: 'users' } })
  }
}

function onVisibilityChange() {
  if (document.visibilityState === 'visible') refresh({ silent: true })
}

onMounted(() => {
  refresh({ silent: true })
  refreshTimer = window.setInterval(() => refresh({ silent: true }), 30_000)
  document.addEventListener('visibilitychange', onVisibilityChange)
})

onBeforeUnmount(() => {
  if (refreshTimer) window.clearInterval(refreshTimer)
  document.removeEventListener('visibilitychange', onVisibilityChange)
})
</script>

<template>
  <el-popover v-model:visible="visible" placement="bottom-end" :width="360" trigger="click" @show="refresh()">
    <template #reference>
      <button type="button" class="notification-button" aria-label="打开站内通知">
        <el-badge :value="unreadCount" :max="99" :hidden="unreadCount === 0">
          <el-icon><Bell /></el-icon>
        </el-badge>
      </button>
    </template>
    <div class="notification-panel">
      <div class="notification-heading">
        <strong>站内通知</strong>
        <div class="notification-actions">
          <span>{{ unreadCount }} 条未读</span>
          <el-button v-if="unreadCount > 0" link type="primary" size="small" @click="markAllRead">全部已读</el-button>
        </div>
      </div>
      <div v-loading="loading" class="notification-list">
        <button
          v-for="item in notifications"
          :key="item.id"
          type="button"
          class="notification-item"
          :class="{ 'is-unread': Number(item.isRead) !== 1 }"
          @click="openNotification(item)"
        >
          <strong>{{ item.title }}</strong>
          <span>{{ item.content }}</span>
          <small>{{ formatDateTime(item.createTime, { seconds: true }) }}</small>
        </button>
        <p v-if="!notifications.length && !loading" class="notification-empty">暂无通知</p>
      </div>
    </div>
  </el-popover>
</template>

<style scoped>
.notification-button { display: inline-grid; width: 40px; height: 40px; place-items: center; border: 1px solid #e3eae7; border-radius: 12px; color: #314c54; background: #fff; cursor: pointer; }
.notification-button .el-icon { font-size: 18px; }
.notification-panel { max-height: 440px; }
.notification-heading { display: flex; justify-content: space-between; align-items: center; padding-bottom: 10px; border-bottom: 1px solid #e3eae7; }
.notification-heading span { color: #718078; font-size: 12px; }
.notification-actions { display: inline-flex; align-items: center; gap: 8px; }
.notification-list { max-height: 380px; overflow: auto; }
.notification-item { display: grid; gap: 5px; width: 100%; padding: 11px 8px; border: 0; border-bottom: 1px solid #eef2f0; text-align: left; background: #fff; cursor: pointer; }
.notification-item.is-unread { background: #f1f8f6; }
.notification-item strong { color: #16343b; font-size: 13px; }
.notification-item span { color: #526a70; font-size: 12px; line-height: 1.5; }
.notification-item small { color: #8a999b; font-size: 11px; }
.notification-empty { padding: 24px 0; margin: 0; color: #718078; text-align: center; font-size: 13px; }
</style>
