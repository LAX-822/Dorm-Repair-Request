<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import {
  assignRepair,
  getBuildings,
  getRepairDetail,
  getRepairs,
  getRepairStats,
  getRooms,
  getWorkers,
  handleRepair,
  submitRepair,
} from '@/api/repairs'

const auth = useAuthStore()
const role = computed(() => auth.role)
const repairs = ref([])
const buildings = ref([])
const rooms = ref([])
const workers = ref([])
const assignDialog = ref(false)
const handleDialog = ref(false)
const detailDialog = ref(false)
const activeRepair = ref(null)
const detailRepair = ref(null)
const loading = ref(false)
const stats = ref({ total: 0, submitted: 0, assigned: 0, processing: 0, completed: 0 })

const statusLabels = {
  SUBMITTED: '已提交',
  ASSIGNED: '已分配',
  PROCESSING: '处理中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}

const workerRepairs = computed(() => repairs.value.filter((repair) => repair.status !== 'COMPLETED'))

const displayedRepairs = computed(() => role.value === 'WORKER' ? workerRepairs.value : repairs.value)

function statusLabel(status) {
  return statusLabels[status] || status
}

const submitForm = reactive({
  buildingId: null,
  roomId: null,
  title: '',
  description: '',
  category: '水电',
  urgency: 'NORMAL',
})
const assignForm = reactive({ workerId: null, remark: '' })
const handleForm = reactive({ handleStatus: 'PROCESSING', handleResult: '' })

async function loadData() {
  loading.value = true
  try {
    const response = await getRepairs()
    repairs.value = response.data || []
    const statsResponse = await getRepairStats()
    stats.value = statsResponse.data || stats.value
    if (role.value === 'ADMIN') {
      const workerResponse = await getWorkers()
      workers.value = workerResponse.data || []
    }
    if (role.value === 'STUDENT') {
      const buildingResponse = await getBuildings()
      buildings.value = buildingResponse.data || []
    }
  } catch (error) {
    ElMessage.error(error?.message || '工单数据加载失败')
  } finally {
    loading.value = false
  }
}

async function loadRooms() {
  submitForm.roomId = null
  if (!submitForm.buildingId) {
    rooms.value = []
    return
  }
  const response = await getRooms(submitForm.buildingId)
  rooms.value = response.data || []
}

async function submit() {
  if (!submitForm.buildingId || !submitForm.roomId || !submitForm.title || !submitForm.description) {
    ElMessage.warning('请填写完整报修信息')
    return
  }
  try {
    await submitRepair({ ...submitForm })
    ElMessage.success('报修已提交')
    Object.assign(submitForm, { buildingId: null, roomId: null, title: '', description: '', category: '水电', urgency: 'NORMAL' })
    rooms.value = []
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '报修提交失败')
  }
}

function openAssign(row) {
  activeRepair.value = row
  assignForm.workerId = row.workerId || null
  assignForm.remark = ''
  assignDialog.value = true
}

async function openDetail(row) {
  try {
    const response = await getRepairDetail(row.id)
    detailRepair.value = response.data
    detailDialog.value = true
  } catch (error) {
    ElMessage.error(error?.message || '工单详情加载失败')
  }
}

async function confirmAssign() {
  if (!assignForm.workerId) {
    ElMessage.warning('请选择维修人员')
    return
  }
  try {
    await assignRepair(activeRepair.value.id, { ...assignForm })
    ElMessage.success('工单分配成功')
    assignDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '工单分配失败')
  }
}

function openHandle(row) {
  activeRepair.value = row
  handleForm.handleStatus = 'PROCESSING'
  handleForm.handleResult = ''
  handleDialog.value = true
}

async function confirmHandle() {
  try {
    await handleRepair(activeRepair.value.id, { ...handleForm })
    ElMessage.success('维修处理已记录')
    handleDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '维修处理保存失败')
  }
}

onMounted(loadData)
</script>

<template>
  <div class="repair-page">
    <div class="page-heading">
      <div>
        <span>报修服务</span>
        <h2>工单管理</h2>
      </div>
    </div>

    <section class="stats-grid" aria-label="工单统计">
      <article><span>全部工单</span><strong>{{ stats.total }}</strong></article>
      <article><span>已提交</span><strong>{{ stats.submitted }}</strong></article>
      <article><span>已分配</span><strong>{{ stats.assigned }}</strong></article>
      <article><span>处理中</span><strong>{{ stats.processing }}</strong></article>
      <article><span>已完成</span><strong>{{ stats.completed }}</strong></article>
    </section>

    <el-card v-if="role === 'STUDENT'" class="submit-card">
      <template #header>提交报修</template>
      <el-form label-position="top" class="submit-form">
        <el-form-item label="宿舍楼">
          <el-select v-model="submitForm.buildingId" placeholder="请选择宿舍楼" @change="loadRooms">
            <el-option v-for="building in buildings" :key="building.id" :label="building.name" :value="building.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="房间">
          <el-select v-model="submitForm.roomId" placeholder="请选择房间">
            <el-option v-for="room in rooms" :key="room.id" :label="room.roomNo" :value="room.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="故障分类">
          <el-select v-model="submitForm.category">
            <el-option label="水电" value="水电" />
            <el-option label="家具" value="家具" />
            <el-option label="门窗" value="门窗" />
            <el-option label="网络" value="网络" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>
        <el-form-item label="紧急程度">
          <el-select v-model="submitForm.urgency">
            <el-option label="低" value="LOW" />
            <el-option label="普通" value="NORMAL" />
            <el-option label="高" value="HIGH" />
          </el-select>
        </el-form-item>
        <el-form-item label="报修标题" class="span-2">
          <el-input v-model="submitForm.title" maxlength="100" />
        </el-form-item>
        <el-form-item label="故障描述" class="span-2">
          <el-input v-model="submitForm.description" type="textarea" :rows="4" maxlength="1000" />
        </el-form-item>
        <div class="form-actions span-2">
          <el-button type="primary" @click="submit">提交报修</el-button>
        </div>
      </el-form>
    </el-card>

    <el-card class="list-card">
      <template #header>{{ role === 'STUDENT' ? '我的报修' : role === 'WORKER' ? '我的维修工单' : '全部工单' }}</template>
      <el-table :data="displayedRepairs" v-loading="loading" empty-text="暂无工单">
        <el-table-column prop="orderNo" label="工单号" width="150" />
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column label="位置" width="120">
          <template #default="{ row }">{{ row.buildingName }} {{ row.roomNo }}</template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="90" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="workerName" label="维修人员" width="110" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        <el-table-column v-if="role === 'ADMIN'" label="操作" width="100">
          <template #default="{ row }">
            <el-button size="small" @click="openAssign(row)">分配</el-button>
          </template>
        </el-table-column>
        <el-table-column v-if="role === 'WORKER'" label="操作" width="100">
          <template #default="{ row }">
            <el-button size="small" :disabled="row.status === 'COMPLETED'" @click="openHandle(row)">处理</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="detailDialog" title="工单详情" width="620px">
      <template v-if="detailRepair">
        <dl class="detail-grid">
          <div><dt>工单号</dt><dd>{{ detailRepair.orderNo }}</dd></div>
          <div><dt>状态</dt><dd>{{ statusLabel(detailRepair.status) }}</dd></div>
          <div><dt>学生</dt><dd>{{ detailRepair.studentName || '—' }}</dd></div>
          <div><dt>维修人员</dt><dd>{{ detailRepair.workerName || '待分配' }}</dd></div>
          <div><dt>位置</dt><dd>{{ detailRepair.buildingName }} {{ detailRepair.roomNo }}</dd></div>
          <div><dt>分类</dt><dd>{{ detailRepair.category }}</dd></div>
          <div class="detail-wide"><dt>标题</dt><dd>{{ detailRepair.title }}</dd></div>
          <div class="detail-wide"><dt>故障描述</dt><dd>{{ detailRepair.description }}</dd></div>
        </dl>
      </template>
    </el-dialog>

    <el-dialog v-model="assignDialog" title="分配维修人员" width="420px">
      <el-select v-model="assignForm.workerId" placeholder="请选择维修人员" style="width: 100%">
        <el-option v-for="worker in workers" :key="worker.id" :label="worker.realName" :value="worker.id" />
      </el-select>
      <el-input v-model="assignForm.remark" class="dialog-input" type="textarea" :rows="3" placeholder="分配备注" />
      <template #footer>
        <el-button @click="assignDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmAssign">确定分配</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="handleDialog" title="维修处理" width="420px">
      <el-radio-group v-model="handleForm.handleStatus">
        <el-radio value="PROCESSING">处理中</el-radio>
        <el-radio value="COMPLETED">已完成</el-radio>
      </el-radio-group>
      <el-input v-model="handleForm.handleResult" class="dialog-input" type="textarea" :rows="4" placeholder="维修说明" />
      <template #footer>
        <el-button @click="handleDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmHandle">保存处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.repair-page { display: grid; gap: 18px; }
.page-heading h2 { margin: 4px 0 0; }
.page-heading span { color: #718078; font-size: 13px; }
.submit-card, .list-card { border-radius: 14px; }
.submit-form { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 18px; }
.submit-form :deep(.el-select) { width: 100%; }
.span-2 { grid-column: 1 / -1; }
.form-actions { display: flex; justify-content: flex-end; }
.dialog-input { margin-top: 14px; }
.stats-grid { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 12px; }
.stats-grid article { display: flex; flex-direction: column; gap: 6px; padding: 16px; border: 1px solid #e3ebe7; border-radius: 12px; background: #fff; }
.stats-grid span { color: #718078; font-size: 13px; }
.stats-grid strong { color: #16343b; font-size: 24px; }
.detail-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; margin: 0; }
.detail-grid div { padding: 10px 12px; border-radius: 8px; background: #f7f9f8; }
.detail-grid dt { color: #718078; font-size: 12px; }
.detail-grid dd { margin: 5px 0 0; color: #21343a; }
.detail-grid .detail-wide { grid-column: 1 / -1; }
@media (max-width: 900px) { .stats-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
@media (max-width: 700px) { .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } .detail-grid { grid-template-columns: 1fr; } .detail-grid .detail-wide { grid-column: auto; } }
@media (max-width: 700px) { .submit-form { grid-template-columns: 1fr; } .span-2 { grid-column: auto; } }
</style>
