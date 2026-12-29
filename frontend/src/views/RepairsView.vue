<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/format'
import {
  assignRepair,
  cancelRepair,
  deleteRepairAttachment,
  evaluateRepair,
  getBuildings,
  getCategories,
  getRepairDetail,
  getRepairAttachments,
  getAttachmentContent,
  getRepairEvaluation,
  getRepairHandling,
  getRepairs,
  getRepairStats,
  getRooms,
  getWorkers,
  handleRepair,
  submitRepair,
  suggestRepair,
  uploadRepairAttachment,
} from '@/api/repairs'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const role = computed(() => auth.role)
const repairs = ref([])
const categories = ref([])
const buildings = ref([])
const rooms = ref([])
const workers = ref([])
const assignDialog = ref(false)
const handleDialog = ref(false)
const detailDialog = ref(false)
const activeRepair = ref(null)
const detailRepair = ref(null)
const handlingRecords = ref([])
const evaluation = ref(null)
const attachmentPreviews = ref([])
const selectedImages = ref([])
const detailImageInput = ref(null)
const evaluationForm = reactive({ rating: 5, comment: '' })
const loading = ref(false)
const stats = ref({ total: 0, submitted: 0, assigned: 0, processing: 0, completed: 0, cancelled: 0 })
const filters = reactive({ keyword: '', status: '', category: '' })
const currentPage = ref(1)
const pageSize = ref(10)

const statusLabels = {
  SUBMITTED: '已提交',
  ASSIGNED: '已分配',
  PROCESSING: '处理中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}

const urgencyLabels = {
  LOW: '低',
  NORMAL: '普通',
  HIGH: '高',
}

const filteredRepairs = computed(() => repairs.value.filter((repair) => {
  const keyword = filters.keyword.trim().toLowerCase()
  const matchesKeyword = !keyword || [repair.orderNo, repair.title, repair.buildingName, repair.roomNo]
    .some((value) => String(value || '').toLowerCase().includes(keyword))
  return matchesKeyword
    && (!filters.status || repair.status === filters.status)
    && (!filters.category || repair.category === filters.category)
}))
const pagedRepairs = computed(() => filteredRepairs.value.slice((currentPage.value - 1) * pageSize.value, currentPage.value * pageSize.value))

watch(() => [filters.keyword, filters.status, filters.category], () => {
  currentPage.value = 1
})

function statusLabel(status) {
  return statusLabels[status] || status
}

function urgencyLabel(urgency) {
  return urgencyLabels[urgency] || urgency || '普通'
}

function urgencyTagType(urgency) {
  if (urgency === 'HIGH') return 'danger'
  if (urgency === 'LOW') return 'info'
  return 'warning'
}

function defaultCategory() {
  return categories.value.length ? categories.value[0].name : ''
}

function canAssign(row) {
  return ['SUBMITTED', 'ASSIGNED'].includes(row.status)
}

function canHandle(row) {
  return ['ASSIGNED', 'PROCESSING'].includes(row.status)
}

function canCancel(row) {
  if (role.value === 'STUDENT') return row.status === 'SUBMITTED'
  if (role.value === 'ADMIN') return !['COMPLETED', 'CANCELLED'].includes(row.status)
  return false
}

const submitForm = reactive({
  buildingId: null,
  roomId: null,
  title: '',
  description: '',
  category: '',
  urgency: 'NORMAL',
})
const assignForm = reactive({ workerId: null, remark: '' })
const handleForm = reactive({ handleStatus: 'PROCESSING', handleResult: '' })

async function loadData() {
  loading.value = true
  try {
    const [repairsResponse, statsResponse, categoriesResponse] = await Promise.all([
      getRepairs(),
      getRepairStats(),
      getCategories(),
    ])
    repairs.value = repairsResponse.data || []
    stats.value = { ...stats.value, ...(statsResponse.data || {}) }
    categories.value = categoriesResponse.data || []

    if (role.value === 'STUDENT' && !categories.value.some((category) => category.name === submitForm.category)) {
      submitForm.category = defaultCategory()
    }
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
  if (!submitForm.buildingId || !submitForm.roomId || !submitForm.title || !submitForm.description || !submitForm.category) {
    ElMessage.warning('请填写完整报修信息')
    return
  }
  try {
    const response = await submitRepair({ ...submitForm })
    const createdOrder = response.data
    let uploadedImages = 0
    for (const file of selectedImages.value) {
      try {
        await uploadRepairAttachment(createdOrder.id, file)
        uploadedImages += 1
      } catch (error) {
        ElMessage.warning(`工单已创建，但图片“${file.name}”上传失败：${error?.message || '请稍后重试'}`)
      }
    }
    if (uploadedImages === selectedImages.value.length) {
      ElMessage.success('报修已提交')
    }
    Object.assign(submitForm, { buildingId: null, roomId: null, title: '', description: '', category: defaultCategory(), urgency: 'NORMAL' })
    selectedImages.value = []
    rooms.value = []
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '报修提交失败')
  }
}

function selectRepairImages(event) {
  const chosen = Array.from(event.target.files || [])
  if (chosen.length > 5) {
    ElMessage.warning('每张工单最多选择 5 张图片')
    selectedImages.value = chosen.slice(0, 5)
  } else {
    selectedImages.value = chosen
  }
  const invalid = selectedImages.value.find((file) => !['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024)
  if (invalid) {
    ElMessage.warning('仅支持 JPEG/PNG 图片，且单张不能超过 5 MB')
    selectedImages.value = selectedImages.value.filter((file) => ['image/jpeg', 'image/png'].includes(file.type) && file.size <= 5 * 1024 * 1024)
  }
  event.target.value = ''
}

function removeSelectedImage(index) {
  selectedImages.value.splice(index, 1)
}

function clearAttachmentPreviews() {
  for (const item of attachmentPreviews.value) URL.revokeObjectURL(item.url)
  attachmentPreviews.value = []
}

async function loadAttachmentPreviews(orderId) {
  clearAttachmentPreviews()
  const response = await getRepairAttachments(orderId)
  const metadata = response.data || []
  const previews = await Promise.all(metadata.map(async (attachment) => {
    const blob = await getAttachmentContent(attachment.id)
    return { ...attachment, url: URL.createObjectURL(blob) }
  }))
  attachmentPreviews.value = previews
}

async function uploadDetailImage(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || !detailRepair.value) return
  if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024) {
    ElMessage.warning('仅支持 JPEG/PNG 图片，且单张不能超过 5 MB')
    return
  }
  try {
    await uploadRepairAttachment(detailRepair.value.id, file)
    await loadAttachmentPreviews(detailRepair.value.id)
    ElMessage.success('图片上传成功')
  } catch (error) {
    ElMessage.error(error?.message || '图片上传失败')
  }
}

async function removeDetailAttachment(attachment) {
  if (!detailRepair.value) return
  try {
    await ElMessageBox.confirm(`确定删除图片“${attachment.originalName}”吗？`, '删除图片', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await deleteRepairAttachment(attachment.id)
    await loadAttachmentPreviews(detailRepair.value.id)
    ElMessage.success('图片已删除')
  } catch (error) {
    ElMessage.error(error?.message || '图片删除失败')
  }
}

async function applySuggestion() {
  if (!submitForm.title && !submitForm.description) {
    ElMessage.warning('请先填写报修标题或故障描述')
    return
  }
  try {
    const response = await suggestRepair({ title: submitForm.title, description: submitForm.description })
    const suggestion = response.data || {}
    // 仅当智能建议的分类仍启用时才应用，避免管理员调整分类后写入无效值
    if (suggestion.category && categories.value.some((category) => category.name === suggestion.category)) {
      submitForm.category = suggestion.category
    }
    if (suggestion.description) submitForm.description = suggestion.description
    ElMessage.success('已使用本地智能辅助优化')
  } catch (error) {
    ElMessage.error(error?.message || '智能辅助失败')
  }
}

function openAssign(row) {
  activeRepair.value = row
  assignForm.workerId = row.workerId || null
  assignForm.remark = row.assignRemark || ''
  assignDialog.value = true
}

async function openDetail(row) {
  try {
    const [response, handlingResponse, evaluationResponse] = await Promise.all([
      getRepairDetail(row.id),
      getRepairHandling(row.id),
      getRepairEvaluation(row.id),
    ])
    await loadAttachmentPreviews(row.id)
    detailRepair.value = response.data
    handlingRecords.value = handlingResponse.data || []
    evaluation.value = evaluationResponse.data || null
    evaluationForm.rating = 5
    evaluationForm.comment = ''
    detailDialog.value = true
  } catch (error) {
    ElMessage.error(error?.message || '工单详情加载失败')
  }
}

async function submitEvaluation() {
  try {
    await evaluateRepair(detailRepair.value.id, { ...evaluationForm })
    ElMessage.success('评价提交成功')
    const response = await getRepairEvaluation(detailRepair.value.id)
    evaluation.value = response.data
  } catch (error) {
    ElMessage.error(error?.message || '评价提交失败')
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
  if (handleForm.handleStatus === 'COMPLETED' && !handleForm.handleResult.trim()) {
    ElMessage.warning('选择“已完成”时请填写维修说明')
    return
  }
  try {
    await handleRepair(activeRepair.value.id, { ...handleForm })
    ElMessage.success('维修处理已记录')
    handleDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '维修处理保存失败')
  }
}

async function confirmCancel(row) {
  try {
    await ElMessageBox.confirm(`确定取消工单 ${row.orderNo} 吗？取消后该工单将不能再继续流转。`, '取消工单', {
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想',
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await cancelRepair(row.id)
    ElMessage.success('工单已取消')
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '取消工单失败')
  }
}

async function consumeOrderQuery() {
  const rawOrderId = route.query.orderId
  if (!rawOrderId) return
  const orderId = Number(rawOrderId)
  const nextQuery = { ...route.query }
  delete nextQuery.orderId
  await router.replace({ name: 'repairs', query: nextQuery })
  if (Number.isInteger(orderId) && orderId > 0) {
    await openDetail({ id: orderId })
  }
}

watch(() => route.query.orderId, (newOrderId) => {
  if (newOrderId) consumeOrderQuery()
})

onMounted(async () => {
  await loadData()
  await consumeOrderQuery()
})
onBeforeUnmount(clearAttachmentPreviews)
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
      <article><span>已取消</span><strong>{{ stats.cancelled }}</strong></article>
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
          <el-select v-model="submitForm.category" placeholder="请选择故障分类">
            <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.name" />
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
          <el-input v-model.trim="submitForm.title" maxlength="100" />
        </el-form-item>
        <el-form-item label="故障描述" class="span-2">
          <el-input v-model="submitForm.description" type="textarea" :rows="4" maxlength="1000" />
        </el-form-item>
        <el-form-item label="故障图片（可选，最多 5 张，每张不超过 5 MB）" class="span-2">
          <input type="file" accept="image/jpeg,image/png" multiple @change="selectRepairImages" />
          <div v-if="selectedImages.length" class="selected-image-list">
            <el-tag
              v-for="(file, index) in selectedImages"
              :key="`${file.name}-${index}`"
              closable
              size="small"
              @close="removeSelectedImage(index)"
            >
              {{ file.name }}
            </el-tag>
          </div>
        </el-form-item>
        <div class="form-actions span-2">
          <el-button @click="applySuggestion">智能分类与描述优化</el-button>
          <el-button type="primary" @click="submit">提交报修</el-button>
        </div>
      </el-form>
    </el-card>

    <el-card class="list-card">
      <template #header>{{ role === 'STUDENT' ? '我的报修' : role === 'WORKER' ? '我的维修工单' : '全部工单' }}</template>
      <div class="filters">
        <el-input v-model="filters.keyword" clearable placeholder="搜索工单号、标题或位置" />
        <el-select v-model="filters.status" clearable placeholder="全部状态">
          <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
        </el-select>
        <el-select v-model="filters.category" clearable placeholder="全部分类">
          <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.name" />
        </el-select>
      </div>
      <el-table :data="pagedRepairs" v-loading="loading" empty-text="暂无符合条件的工单">
        <el-table-column prop="orderNo" label="工单号" width="150" />
        <el-table-column prop="title" label="标题" min-width="170" />
        <el-table-column label="位置" width="115">
          <template #default="{ row }">{{ row.buildingName }} {{ row.roomNo }}</template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="85" />
        <el-table-column label="紧急度" width="85">
          <template #default="{ row }">
            <el-tag :type="urgencyTagType(row.urgency)" size="small" plain>{{ urgencyLabel(row.urgency) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="workerName" label="维修人员" width="100" />
        <el-table-column label="提交时间" width="155">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
              <template v-if="role === 'ADMIN'">
                <el-button v-if="canAssign(row)" size="small" @click="openAssign(row)">
                  {{ row.status === 'ASSIGNED' ? '改派' : '分配' }}
                </el-button>
                <el-button v-if="canCancel(row)" size="small" type="danger" plain @click="confirmCancel(row)">取消</el-button>
              </template>
              <el-button v-if="role === 'STUDENT' && canCancel(row)" size="small" type="danger" plain @click="confirmCancel(row)">取消</el-button>
              <el-button v-if="role === 'WORKER'" size="small" :disabled="!canHandle(row)" @click="openHandle(row)">处理</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :total="filteredRepairs.length"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        background
        class="pagination"
      />
    </el-card>

    <el-dialog v-model="detailDialog" title="工单详情" width="620px" @closed="clearAttachmentPreviews">
      <template v-if="detailRepair">
        <dl class="detail-grid">
          <div><dt>工单号</dt><dd>{{ detailRepair.orderNo }}</dd></div>
          <div><dt>状态</dt><dd>{{ statusLabel(detailRepair.status) }}</dd></div>
          <div><dt>学生</dt><dd>{{ detailRepair.studentName || '—' }}</dd></div>
          <div><dt>维修人员</dt><dd>{{ detailRepair.workerName || '待分配' }}</dd></div>
          <div><dt>位置</dt><dd>{{ detailRepair.buildingName }} {{ detailRepair.roomNo }}</dd></div>
          <div><dt>分类 / 紧急程度</dt><dd>{{ detailRepair.category }} · {{ urgencyLabel(detailRepair.urgency) }}</dd></div>
          <div><dt>提交时间</dt><dd>{{ formatDateTime(detailRepair.createTime, { seconds: true }) }}</dd></div>
          <div><dt>派单时间</dt><dd>{{ detailRepair.assignedTime ? formatDateTime(detailRepair.assignedTime, { seconds: true }) : '—' }}</dd></div>
          <div v-if="detailRepair.assignRemark" class="detail-wide"><dt>分配备注</dt><dd>{{ detailRepair.assignRemark }}</dd></div>
          <div class="detail-wide"><dt>标题</dt><dd>{{ detailRepair.title }}</dd></div>
          <div class="detail-wide"><dt>故障描述</dt><dd>{{ detailRepair.description }}</dd></div>
        </dl>
        <section class="detail-section">
          <div class="section-heading">
            <h4>故障图片</h4>
            <label
              v-if="role === 'STUDENT' && detailRepair.status === 'SUBMITTED' && attachmentPreviews.length < 5"
              class="upload-link"
            >
              添加图片
              <input ref="detailImageInput" type="file" accept="image/jpeg,image/png" @change="uploadDetailImage">
            </label>
          </div>
          <p v-if="!attachmentPreviews.length" class="empty-text">暂无图片</p>
          <div v-else class="attachment-grid">
            <figure v-for="attachment in attachmentPreviews" :key="attachment.id">
              <a :href="attachment.url" target="_blank" rel="noopener noreferrer">
                <img :src="attachment.url" :alt="attachment.originalName">
              </a>
              <div class="attachment-caption">
                <figcaption :title="attachment.originalName">{{ attachment.originalName }}</figcaption>
                <el-button
                  v-if="(role === 'STUDENT' || role === 'ADMIN') && detailRepair.status === 'SUBMITTED'"
                  link
                  type="danger"
                  size="small"
                  @click="removeDetailAttachment(attachment)"
                >
                  删除
                </el-button>
              </div>
            </figure>
          </div>
        </section>
        <section class="detail-section">
          <h4>处理记录</h4>
          <p v-if="!handlingRecords.length" class="empty-text">暂无处理记录</p>
          <div v-for="record in handlingRecords" :key="record.id" class="record-item">
            <strong>{{ statusLabel(record.handleStatus) }}</strong>
            <span>{{ record.workerName }} · {{ record.createTime ? formatDateTime(record.createTime, { seconds: true }) : '时间未知' }}</span>
            <p>{{ record.handleResult || '暂无处理说明' }}</p>
          </div>
        </section>
        <section
          v-if="evaluation || (role === 'STUDENT' && detailRepair.status === 'COMPLETED')"
          class="detail-section"
        >
          <h4>报修评价</h4>
          <template v-if="evaluation">
            <p>评分：{{ evaluation.rating }} / 5</p>
            <p>{{ evaluation.comment || '用户未填写评价内容' }}</p>
          </template>
          <template v-else>
            <el-rate v-model="evaluationForm.rating" />
            <el-input
              v-model="evaluationForm.comment"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="填写评价（可选，最多 500 字）"
              class="evaluation-input"
            />
            <el-button type="primary" @click="submitEvaluation">提交评价</el-button>
          </template>
        </section>
      </template>
    </el-dialog>

    <el-dialog v-model="assignDialog" title="分配维修人员" width="420px">
      <el-select v-model="assignForm.workerId" placeholder="请选择维修人员" style="width: 100%">
        <el-option v-for="worker in workers" :key="worker.id" :label="worker.realName" :value="worker.id" />
      </el-select>
      <el-input
        v-model="assignForm.remark"
        class="dialog-input"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        placeholder="分配备注（可选，最多 500 字）"
      />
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
      <el-input
        v-model="handleForm.handleResult"
        class="dialog-input"
        type="textarea"
        :rows="4"
        maxlength="1000"
        show-word-limit
        placeholder="维修说明（选择“已完成”时必填，最多 1000 字）"
      />
      <p v-if="handleForm.handleStatus === 'COMPLETED'" class="handle-tip">提交后工单将标记为已完成，无法再次处理。</p>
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
.handle-tip { margin: 10px 0 0; font-size: 12px; line-height: 1.6; color: #a2642a; }
.row-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 8px; }
.row-actions :deep(.el-button + .el-button) { margin-left: 0; }
.stats-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 12px; }
.stats-grid article { display: flex; flex-direction: column; gap: 6px; padding: 16px; border: 1px solid #e3ebe7; border-radius: 12px; background: #fff; }
.stats-grid span { color: #718078; font-size: 13px; }
.stats-grid strong { color: #16343b; font-size: 24px; }
.filters { display: grid; grid-template-columns: minmax(220px, 2fr) repeat(2, minmax(150px, 1fr)); gap: 12px; margin-bottom: 14px; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
.detail-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; margin: 0; }
.detail-grid div { padding: 10px 12px; border-radius: 8px; background: #f7f9f8; }
.detail-grid dt { color: #718078; font-size: 12px; }
.detail-grid dd { margin: 5px 0 0; color: #21343a; }
.detail-grid .detail-wide { grid-column: 1 / -1; }
.detail-section { margin-top: 18px; padding-top: 14px; border-top: 1px solid #e3ebe7; }
.detail-section h4 { margin: 0 0 10px; color: #16343b; }
.section-heading { display: flex; align-items: center; justify-content: space-between; }
.upload-link { color: #147a6e; cursor: pointer; font-size: 13px; }
.upload-link input { display: none; }
.image-selection { display: block; margin-top: 8px; color: #718078; font-size: 12px; }
.selected-image-list { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.attachment-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(130px, 1fr)); gap: 12px; }
.attachment-grid figure { min-width: 0; margin: 0; }
.attachment-grid img { display: block; width: 100%; height: 120px; object-fit: cover; border-radius: 8px; background: #f2f5f3; }
.attachment-caption { display: flex; align-items: center; justify-content: space-between; gap: 6px; margin-top: 5px; }
.attachment-grid figcaption { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #718078; font-size: 12px; }
.record-item { display: grid; gap: 4px; padding: 10px 12px; margin-top: 8px; border-radius: 8px; background: #f7f9f8; }
.record-item span { color: #718078; font-size: 12px; }
.record-item p { margin: 2px 0 0; }
.empty-text { color: #718078; }
.evaluation-input { display: block; margin: 10px 0; }
@media (max-width: 900px) { .stats-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
@media (max-width: 700px) { .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } .filters { grid-template-columns: 1fr; } .detail-grid { grid-template-columns: 1fr; } .detail-grid .detail-wide { grid-column: auto; } }
@media (max-width: 700px) { .submit-form { grid-template-columns: 1fr; } .span-2 { grid-column: auto; } }
</style>
