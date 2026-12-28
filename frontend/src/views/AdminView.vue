<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createAdminCategory,
  createAdminUser,
  deleteAdminCategory,
  getAdminCategories,
  getAdminStats,
  getAdminUsers,
  updateAdminCategory,
  updateUserStatus,
} from '@/api/admin'

const activeTab = ref('users')
const users = ref([])
const categories = ref([])
const stats = ref({})
const loading = ref(false)
const workers = computed(() => users.value.filter((user) => user.role === 'WORKER'))
const userDialog = ref(false)
const categoryDialog = ref(false)
const editingCategory = ref(null)
const userForm = reactive({
  username: '',
  password: '',
  realName: '',
  role: 'STUDENT',
  phone: '',
  email: '',
  gender: 0,
  status: 1,
})
const categoryForm = reactive({ name: '', description: '', status: 1 })

const roleLabels = { ADMIN: '管理员', STUDENT: '学生', WORKER: '维修员' }

async function loadAdminData() {
  loading.value = true
  try {
    const [usersResponse, categoriesResponse, statsResponse] = await Promise.all([
      getAdminUsers(),
      getAdminCategories(),
      getAdminStats(),
    ])
    users.value = usersResponse.data || []
    categories.value = categoriesResponse.data || []
    stats.value = statsResponse.data || {}
  } catch (error) {
    ElMessage.error(error?.message || '管理员数据加载失败')
  } finally {
    loading.value = false
  }
}

async function submitUser() {
  if (!userForm.username || !userForm.password || !userForm.realName) {
    ElMessage.warning('请填写账号、密码和姓名')
    return
  }
  if (userForm.password.length < 6) {
    ElMessage.warning('密码长度至少为 6 位')
    return
  }
  try {
    await createAdminUser({ ...userForm })
    ElMessage.success('用户创建成功')
    userDialog.value = false
    Object.assign(userForm, { username: '', password: '', realName: '', role: 'STUDENT', phone: '', email: '', gender: 0, status: 1 })
    await loadAdminData()
  } catch (error) {
    ElMessage.error(error?.message || '用户创建失败')
  }
}

async function toggleStatus(row) {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateUserStatus(row.id, nextStatus)
    row.status = nextStatus
    ElMessage.success(nextStatus === 1 ? '账号已启用' : '账号已停用')
  } catch (error) {
    ElMessage.error(error?.message || '状态更新失败')
  }
}

function openCategory(category = null) {
  editingCategory.value = category
  Object.assign(categoryForm, category ? { name: category.name, description: category.description || '', status: category.status } : { name: '', description: '', status: 1 })
  categoryDialog.value = true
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
      <el-button type="primary" @click="userDialog = true">新增用户</el-button>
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
            <el-table-column label="状态" width="90">
              <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }"><el-button size="small" @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button></template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="维修人员" name="workers">
          <el-table :data="workers" v-loading="loading">
            <el-table-column prop="username" label="工号" width="140" />
            <el-table-column prop="realName" label="姓名" width="120" />
            <el-table-column prop="phone" label="手机号" width="140" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }"><el-button size="small" @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button></template>
            </el-table-column>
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
            <el-table-column label="状态" width="90">
              <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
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

    <el-dialog v-model="userDialog" title="新增用户" width="520px">
      <el-form label-position="top">
        <el-form-item label="账号"><el-input v-model="userForm.username" maxlength="50" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="userForm.password" type="password" show-password maxlength="50" placeholder="6 到 50 位" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="userForm.realName" maxlength="50" /></el-form-item>
        <el-form-item label="角色"><el-select v-model="userForm.role" style="width:100%"><el-option label="管理员" value="ADMIN" /><el-option label="学生" value="STUDENT" /><el-option label="维修员" value="WORKER" /></el-select></el-form-item>
        <el-form-item label="手机号"><el-input v-model="userForm.phone" maxlength="20" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="userDialog=false">取消</el-button><el-button type="primary" @click="submitUser">创建</el-button></template>
    </el-dialog>

    <el-dialog v-model="categoryDialog" :title="editingCategory ? '编辑分类' : '新增分类'" width="460px">
      <el-form label-position="top">
        <el-form-item label="分类名称"><el-input v-model="categoryForm.name" maxlength="30" show-word-limit /></el-form-item>
        <el-form-item label="说明"><el-input v-model="categoryForm.description" type="textarea" :rows="3" maxlength="200" show-word-limit /></el-form-item>
        <el-form-item label="状态"><el-radio-group v-model="categoryForm.status"><el-radio :value="1">启用</el-radio><el-radio :value="0">停用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button @click="categoryDialog=false">取消</el-button><el-button type="primary" @click="submitCategory">保存</el-button></template>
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
@media (max-width: 900px) { .stats-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
@media (max-width: 700px) { .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
