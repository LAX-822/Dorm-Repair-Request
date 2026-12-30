<!--
  【代码分类】前端界面与交互实现（业务视图）—— 成员 4 负责
  【核心功能】管理员后台治理视图：维修员绩效看板、用户/角色/重置密码管理、
  宿舍楼栋与房间级联启停管理、报修分类管理及不可变操作审计日志查看。
-->
<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { formatDateTime } from '@/utils/format'
import {
  createAdminCategory,
  createAdminBuilding,
  createAdminRoom,
  createAdminUser,
  deleteAdminCategory,
  getAdminAuditEvents,
  getAdminBuildings,
  getAdminCategories,
  getAdminRooms,
  getAdminStats,
  getAdminUsers,
  getAdminWorkerStats,
  updateAdminCategory,
  updateAdminBuilding,
  updateAdminBuildingStatus,
  updateAdminRoom,
  updateAdminRoomStatus,
  updateAdminUser,
  resetAdminUserPassword,
  updateUserStatus,
} from '@/api/admin'

const route = useRoute()
const VALID_TABS = new Set(['users', 'workers', 'buildings', 'rooms', 'audit', 'categories'])
const activeTab = ref(VALID_TABS.has(String(route.query.tab || '')) ? String(route.query.tab) : 'users')

watch(() => route.query.tab, (tab) => {
  if (tab && VALID_TABS.has(String(tab))) {
    activeTab.value = String(tab)
  }
})
const users = ref([])
const workerStats = ref([])
const categories = ref([])
const stats = ref({})
const buildings = ref([])
const rooms = ref([])
const auditEvents = ref([])
const selectedBuildingId = ref(null)
const loading = ref(false)
const workers = computed(() => {
  const perfMap = new Map(workerStats.value.map((item) => [Number(item.id), item]))
  return users.value
    .filter((user) => user.role === 'WORKER')
    .map((user) => {
      const perf = perfMap.get(Number(user.id)) || {}
      return {
        ...user,
        activeOrders: Number(perf.activeOrders || 0),
        completedOrders: Number(perf.completedOrders || 0),
        ratingCount: Number(perf.ratingCount || 0),
        avgRating: perf.avgRating == null ? null : Number(perf.avgRating),
        lowRatingCount: Number(perf.lowRatingCount || 0),
      }
    })
})
const activeBuildings = computed(() => buildings.value.filter((building) => building.status === 1))
const filteredRooms = computed(() => selectedBuildingId.value
  ? rooms.value.filter((room) => room.buildingId === selectedBuildingId.value)
  : rooms.value)
const userDialog = ref(false)
const categoryDialog = ref(false)
const buildingDialog = ref(false)
const roomDialog = ref(false)
const editingCategory = ref(null)
const editingUser = ref(null)
const editingBuilding = ref(null)
const editingRoom = ref(null)
const userForm = reactive({
  username: '',
  password: '',
  realName: '',
  role: 'STUDENT',
  phone: '',
  email: '',
  gender: 0,
  status: 1,
  buildingName: '',
  roomNo: '',
})
const categoryForm = reactive({ name: '', description: '', status: 1 })
const buildingForm = reactive({ name: '', description: '', status: 1 })
const roomForm = reactive({ buildingId: null, roomNo: '', floor: '', status: 1 })

const roleLabels = { ADMIN: '管理员', STUDENT: '学生', WORKER: '维修员' }

async function loadAdminData() {
  loading.value = true
  try {
    const [usersResponse, categoriesResponse, statsResponse, buildingsResponse, roomsResponse, auditResponse, workerStatsResponse] = await Promise.all([
      getAdminUsers(),
      getAdminCategories(),
      getAdminStats(),
      getAdminBuildings(),
      getAdminRooms(),
      getAdminAuditEvents(),
      getAdminWorkerStats(),
    ])
    users.value = usersResponse.data || []
    categories.value = categoriesResponse.data || []
    stats.value = statsResponse.data || {}
    buildings.value = buildingsResponse.data || []
    rooms.value = roomsResponse.data || []
    auditEvents.value = auditResponse.data || []
    workerStats.value = workerStatsResponse.data || []
  } catch (error) {
    ElMessage.error(error?.message || '管理员数据加载失败')
  } finally {
    loading.value = false
  }
}

async function submitUser() {
  const isEditing = Boolean(editingUser.value)
  if (!userForm.realName.trim() || (!isEditing && (!userForm.username.trim() || !userForm.password))) {
    ElMessage.warning(isEditing ? '请填写姓名' : '请填写账号、初始密码和姓名')
    return
  }
  if (!isEditing && !/^[A-Za-z0-9._@-]{3,50}$/.test(userForm.username.trim())) {
    ElMessage.warning('账号仅支持 3 到 50 位字母、数字及 . _ @ -')
    return
  }
  if (!isEditing && (userForm.password.length < 6 || userForm.password.length > 72)) {
    ElMessage.warning('密码长度需为 6 到 72 位')
    return
  }
  try {
    if (isEditing) {
      const { username, password, status, ...profile } = userForm
      await updateAdminUser(editingUser.value.id, profile)
      ElMessage.success('用户资料已更新')
    } else {
      await createAdminUser({ ...userForm })
      ElMessage.success('用户创建成功')
    }
    userDialog.value = false
    editingUser.value = null
    Object.assign(userForm, { username: '', password: '', realName: '', role: 'STUDENT', phone: '', email: '', gender: 0, status: 1, buildingName: '', roomNo: '' })
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || (isEditing ? '用户资料保存失败' : '用户创建失败'))
  }
}

function openUser(user = null) {
  editingUser.value = user
  Object.assign(userForm, user
    ? { username: user.username, password: '', realName: user.realName, role: user.role, phone: user.phone || '', email: user.email || '', gender: user.gender ?? 0, status: user.status, buildingName: user.buildingName || '', roomNo: user.roomNo || '' }
    : { username: '', password: '', realName: '', role: 'STUDENT', phone: '', email: '', gender: 0, status: 1, buildingName: '', roomNo: '' })
  userDialog.value = true
}

async function resetPassword(user) {
  try {
    const { value } = await ElMessageBox.prompt('请输入新密码（6 到 72 位）', `重置 ${user.username} 的密码`, {
      inputType: 'password',
      inputPattern: /^.{6,72}$/,
      inputErrorMessage: '密码长度必须为 6 到 72 位',
      confirmButtonText: '确认重置',
      cancelButtonText: '取消',
    })
    await resetAdminUserPassword(user.id, value)
    ElMessage.success('密码已重置')
    await loadAdminData()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error?.message || '密码重置失败')
  }
}

async function toggleStatus(row) {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateUserStatus(row.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '账号已启用' : '账号已停用')
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '状态更新失败')
  }
}

function openCategory(category = null) {
  editingCategory.value = category
  Object.assign(categoryForm, category ? { name: category.name, description: category.description || '', status: category.status } : { name: '', description: '', status: 1 })
  categoryDialog.value = true
}

function openBuilding(building = null) {
  editingBuilding.value = building
  Object.assign(buildingForm, building
    ? { name: building.name, description: building.description || '', status: building.status }
    : { name: '', description: '', status: 1 })
  buildingDialog.value = true
}

async function submitBuilding() {
  if (!buildingForm.name.trim()) {
    ElMessage.warning('请填写楼栋名称')
    return
  }
  try {
    if (editingBuilding.value) await updateAdminBuilding(editingBuilding.value.id, { ...buildingForm })
    else await createAdminBuilding({ ...buildingForm })
    ElMessage.success('楼栋信息已保存')
    buildingDialog.value = false
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '楼栋保存失败')
  }
}

async function toggleBuildingStatus(building) {
  const nextStatus = building.status === 1 ? 0 : 1
  try {
    await updateAdminBuildingStatus(building.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '楼栋已启用' : '楼栋已停用')
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '楼栋状态更新失败')
  }
}

function openRoom(room = null) {
  editingRoom.value = room
  Object.assign(roomForm, room
    ? { buildingId: room.buildingId, roomNo: room.roomNo, floor: room.floor || '', status: room.status }
    : { buildingId: activeBuildings.value[0]?.id || null, roomNo: '', floor: '', status: 1 })
  roomDialog.value = true
}

async function submitRoom() {
  if (!roomForm.buildingId || !roomForm.roomNo.trim()) {
    ElMessage.warning('请选择楼栋并填写房间号')
    return
  }
  try {
    if (editingRoom.value) await updateAdminRoom(editingRoom.value.id, { ...roomForm })
    else await createAdminRoom({ ...roomForm })
    ElMessage.success('房间信息已保存')
    roomDialog.value = false
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '房间保存失败')
  }
}

async function toggleRoomStatus(room) {
  const nextStatus = room.status === 1 ? 0 : 1
  try {
    await updateAdminRoomStatus(room.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '房间已启用' : '房间已停用')
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '房间状态更新失败')
  }
}

async function submitCategory() {
  if (!categoryForm.name) {
    ElMessage.warning('请填写分类名称')
    return
  }
  try {
    if (editingCategory.value) {
      await updateAdminCategory(editingCategory.value.id, { ...categoryForm })
    } else {
      await createAdminCategory({ ...categoryForm })
    }
    ElMessage.success('分类已保存')
    categoryDialog.value = false
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '分类保存失败')
  }
}

async function removeCategory(category) {
  try {
    await ElMessageBox.confirm(`确定删除分类“${category.name}”？`, '删除分类', { type: 'warning' })
    await deleteAdminCategory(category.id)
    ElMessage.success('分类已删除')
    await loadAdminData()
  } catch (error) {
    if (error !== 'cancel') ElMessage.error(error?.message || '分类删除失败')
  }
}

onMounted(loadAdminData)
</script>

<template>
  <div class="admin-page">
    <div class="page-heading">
      <div><span>平台管理</span><h2>管理员控制台</h2></div>
      <el-button type="primary" @click="openUser()">新增用户</el-button>
    </div>

    <section class="stats-grid">
      <article><span>用户总数</span><strong>{{ stats.users || 0 }}</strong></article>
      <article><span>维修人员</span><strong>{{ stats.workers || 0 }}</strong></article>
      <article><span>工单总数</span><strong>{{ stats.orders || 0 }}</strong></article>
      <article><span>处理中</span><strong>{{ stats.processing || 0 }}</strong></article>
      <article><span>已完成</span><strong>{{ stats.completed || 0 }}</strong></article>
      <article><span>已取消</span><strong>{{ stats.cancelled || 0 }}</strong></article>
    </section>

    <el-card class="chart-card">
      <template #header>工单状态分布</template>
      <div class="status-chart">
        <div v-for="item in [
          { label: '已提交', value: stats.submitted || 0 },
          { label: '已分配', value: stats.assigned || 0 },
          { label: '处理中', value: stats.processing || 0 },
          { label: '已完成', value: stats.completed || 0 },
          { label: '已取消', value: stats.cancelled || 0 },
        ]" :key="item.label" class="chart-row">
          <span>{{ item.label }}</span>
          <div class="chart-track"><i :style="{ width: `${Math.max(item.value ? 8 : 0, item.value / Math.max(stats.orders || 1, 1) * 100)}%` }"></i></div>
          <strong>{{ item.value }}</strong>
        </div>
      </div>
    </el-card>

    <el-card>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="用户管理" name="users">
          <el-table :data="users" v-loading="loading">
            <el-table-column prop="username" label="账号" width="140" />
            <el-table-column prop="realName" label="姓名" width="120" />
            <el-table-column label="角色" width="100">
              <template #default="{ row }">{{ roleLabels[row.role] || row.role }}</template>
            </el-table-column>
            <el-table-column prop="phone" label="手机号" width="140" />
            <el-table-column prop="email" label="邮箱" min-width="180" />
            <el-table-column label="状态" width="115">
              <template #default="{ row }">
                <el-tag v-if="row.status !== 1" type="info">停用</el-tag>
                <el-tag v-else-if="row.buildingStatus === 0" type="warning">随楼栋停用</el-tag>
                <el-tag v-else type="success">启用</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openUser(row)">编辑</el-button>
                <el-button link type="primary" size="small" @click="resetPassword(row)">重置密码</el-button>
                <el-button size="small" @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="维修人员与绩效" name="workers">
          <el-table :data="workers" v-loading="loading">
            <el-table-column prop="username" label="工号" width="120" />
            <el-table-column prop="realName" label="姓名" width="110" />
            <el-table-column prop="phone" label="手机号" width="135" />
            <el-table-column label="当前在途" width="100">
              <template #default="{ row }">
                <el-tag :type="row.activeOrders > 0 ? 'warning' : 'info'" size="small">{{ row.activeOrders }} 单</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="累计完工" width="100">
              <template #default="{ row }"><strong>{{ row.completedOrders }}</strong> 单</template>
            </el-table-column>
            <el-table-column label="服务评分" min-width="170">
              <template #default="{ row }">
                <template v-if="row.ratingCount > 0">
                  <span class="worker-rating">★ {{ row.avgRating.toFixed(1) }}</span>
                  <small class="worker-rating-count">（{{ row.ratingCount }} 评）</small>
                  <el-tag v-if="row.lowRatingCount > 0" type="danger" size="small" plain style="margin-left: 6px">
                    低分 {{ row.lowRatingCount }}
                  </el-tag>
                </template>
                <span v-else class="worker-no-rating">暂无评价</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openUser(row)">编辑</el-button>
                <el-button link type="primary" size="small" @click="resetPassword(row)">重置密码</el-button>
                <el-button size="small" @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="楼栋管理" name="buildings">
          <div class="tab-actions"><el-button type="primary" @click="openBuilding()">新增楼栋</el-button></div>
          <el-table :data="buildings" v-loading="loading">
            <el-table-column prop="name" label="楼栋名称" width="150" />
            <el-table-column prop="description" label="说明" min-width="220" />
            <el-table-column label="状态" width="115">
              <template #default="{ row }">
                <el-tag v-if="row.status !== 1" type="info">停用</el-tag>
                <el-tag v-else-if="row.buildingStatus === 0" type="warning">随楼栋停用</el-tag>
                <el-tag v-else type="success">启用</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button size="small" @click="openBuilding(row)">编辑</el-button>
                <el-button size="small" @click="toggleBuildingStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="房间管理" name="rooms">
          <div class="tab-actions">
            <el-select v-model="selectedBuildingId" clearable placeholder="全部楼栋" style="width: 180px">
              <el-option v-for="building in buildings" :key="building.id" :label="building.name" :value="building.id" />
            </el-select>
            <el-button type="primary" @click="openRoom()">新增房间</el-button>
          </div>
          <el-table :data="filteredRooms" v-loading="loading">
            <el-table-column prop="buildingName" label="楼栋" width="140" />
            <el-table-column prop="roomNo" label="房间号" width="130" />
            <el-table-column prop="floor" label="楼层" width="100" />
            <el-table-column label="状态" width="115">
              <template #default="{ row }">
                <el-tag v-if="row.status !== 1" type="info">停用</el-tag>
                <el-tag v-else-if="row.buildingStatus === 0" type="warning">随楼栋停用</el-tag>
                <el-tag v-else type="success">启用</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <el-button size="small" @click="openRoom(row)">编辑</el-button>
                <el-button size="small" @click="toggleRoomStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="操作审计" name="audit">
          <el-table :data="auditEvents" v-loading="loading">
            <el-table-column label="时间" width="175">
              <template #default="{ row }">{{ formatDateTime(row.createTime, { seconds: true }) }}</template>
            </el-table-column>
            <el-table-column prop="actorName" label="操作人" width="110" />
            <el-table-column prop="actorRole" label="角色" width="100" />
            <el-table-column prop="action" label="操作" width="180" />
            <el-table-column prop="entityType" label="对象" width="120" />
            <el-table-column prop="entityId" label="对象 ID" width="90" />
            <el-table-column prop="oldValues" label="变更前" min-width="180" show-overflow-tooltip />
            <el-table-column prop="newValues" label="变更后" min-width="180" show-overflow-tooltip />
            <el-table-column prop="remoteAddr" label="来源地址" width="130" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="分类管理" name="categories">
          <div class="tab-actions">
            <span class="tab-tip">被工单使用的分类不能删除，请改为停用；分类改名会同步历史工单。</span>
            <el-button type="primary" @click="openCategory()">新增分类</el-button>
          </div>
          <el-table :data="categories" v-loading="loading">
            <el-table-column prop="name" label="分类名称" width="150" />
            <el-table-column prop="description" label="说明" min-width="240" />
            <el-table-column label="状态" width="115">
              <template #default="{ row }">
                <el-tag v-if="row.status !== 1" type="info">停用</el-tag>
                <el-tag v-else-if="row.buildingStatus === 0" type="warning">随楼栋停用</el-tag>
                <el-tag v-else type="success">启用</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170">
              <template #default="{ row }">
                <el-button size="small" @click="openCategory(row)">编辑</el-button>
                <el-button size="small" type="danger" @click="removeCategory(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="userDialog" :title="editingUser ? '编辑用户' : '新增用户'" width="560px">
      <el-form label-position="top">
        <el-form-item label="账号"><el-input v-model.trim="userForm.username" maxlength="50" placeholder="3 到 50 位字母、数字及 . _ @ -" :disabled="Boolean(editingUser)" /></el-form-item>
        <el-form-item v-if="!editingUser" label="初始密码"><el-input v-model="userForm.password" type="password" show-password maxlength="72" placeholder="6 到 72 位" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model.trim="userForm.realName" maxlength="50" /></el-form-item>
        <el-form-item label="角色"><el-select v-model="userForm.role" style="width:100%"><el-option label="管理员" value="ADMIN" /><el-option label="学生" value="STUDENT" /><el-option label="维修员" value="WORKER" /></el-select></el-form-item>
        <el-form-item label="性别"><el-select v-model="userForm.gender" style="width:100%"><el-option label="未知" :value="0" /><el-option label="男" :value="1" /><el-option label="女" :value="2" /></el-select></el-form-item>
        <el-form-item label="手机号"><el-input v-model.trim="userForm.phone" maxlength="20" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model.trim="userForm.email" maxlength="100" /></el-form-item>
        <template v-if="userForm.role === 'STUDENT'">
          <el-form-item label="宿舍楼（选填）">
            <el-select v-model="userForm.buildingName" clearable placeholder="选择楼栋" style="width:100%" @change="userForm.roomNo = ''">
              <el-option
                v-for="building in buildings"
                :key="building.id"
                :label="building.name"
                :value="building.name"
                :disabled="building.status !== 1 && building.name !== userForm.buildingName"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="房间号（选填）">
            <el-select v-model="userForm.roomNo" clearable placeholder="选择房间" style="width:100%">
              <el-option v-for="room in rooms.filter((item) => item.status === 1 && item.buildingStatus !== 0 && item.buildingName === userForm.buildingName)" :key="room.id" :label="room.roomNo" :value="room.roomNo" />
            </el-select>
          </el-form-item>
        </template>
      </el-form>
      <template #footer><el-button @click="userDialog=false">取消</el-button><el-button type="primary" @click="submitUser">{{ editingUser ? '保存' : '创建' }}</el-button></template>
    </el-dialog>

    <el-dialog v-model="categoryDialog" :title="editingCategory ? '编辑分类' : '新增分类'" width="460px">
      <el-form label-position="top">
        <el-form-item label="分类名称"><el-input v-model.trim="categoryForm.name" maxlength="30" show-word-limit /></el-form-item>
        <el-form-item label="说明"><el-input v-model="categoryForm.description" type="textarea" :rows="3" maxlength="200" show-word-limit /></el-form-item>
        <el-form-item label="状态"><el-radio-group v-model="categoryForm.status"><el-radio :value="1">启用</el-radio><el-radio :value="0">停用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button @click="categoryDialog=false">取消</el-button><el-button type="primary" @click="submitCategory">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="buildingDialog" :title="editingBuilding ? '编辑楼栋' : '新增楼栋'" width="460px">
      <el-form label-position="top">
        <el-form-item label="楼栋名称"><el-input v-model.trim="buildingForm.name" maxlength="50" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="buildingForm.description" maxlength="200" /></el-form-item>
        <el-form-item label="状态"><el-radio-group v-model="buildingForm.status"><el-radio :value="1">启用</el-radio><el-radio :value="0">停用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button @click="buildingDialog=false">取消</el-button><el-button type="primary" @click="submitBuilding">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="roomDialog" :title="editingRoom ? '编辑房间' : '新增房间'" width="460px">
      <el-form label-position="top">
        <el-form-item label="楼栋">
          <el-select v-model="roomForm.buildingId" style="width:100%">
            <el-option
              v-for="building in buildings"
              :key="building.id"
              :label="building.name"
              :value="building.id"
              :disabled="building.status !== 1 && building.id !== roomForm.buildingId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="房间号"><el-input v-model.trim="roomForm.roomNo" maxlength="20" /></el-form-item>
        <el-form-item label="楼层"><el-input v-model.trim="roomForm.floor" maxlength="20" /></el-form-item>
        <el-form-item label="状态"><el-radio-group v-model="roomForm.status"><el-radio :value="1">启用</el-radio><el-radio :value="0">停用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button @click="roomDialog=false">取消</el-button><el-button type="primary" @click="submitRoom">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-page { display: grid; gap: 18px; }
.page-heading { display: flex; align-items: center; justify-content: space-between; }
.page-heading h2 { margin: 4px 0 0; }
.page-heading span { color: #718078; font-size: 13px; }
.stats-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 12px; }
.stats-grid article { display: flex; flex-direction: column; gap: 6px; padding: 16px; border: 1px solid #e3ebe7; border-radius: 12px; background: #fff; }
.stats-grid span { color: #718078; font-size: 13px; }
.stats-grid strong { color: #16343b; font-size: 24px; }
.tab-actions { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
.tab-tip { font-size: 12px; line-height: 1.6; color: #7a8c90; }
.chart-card { border-radius: 14px; }
.status-chart { display: grid; gap: 12px; }
.chart-row { display: grid; grid-template-columns: 70px 1fr 36px; align-items: center; gap: 12px; }
.chart-track { height: 12px; overflow: hidden; border-radius: 999px; background: #edf2ef; }
.chart-track i { display: block; height: 100%; min-width: 0; border-radius: inherit; background: #147a6e; }
.chart-row strong { text-align: right; }
.worker-rating { font-weight: 700; color: #d9822b; }
.worker-rating-count, .worker-no-rating { font-size: 12px; color: #7a8c90; }
@media (max-width: 900px) { .stats-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
@media (max-width: 700px) { .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
