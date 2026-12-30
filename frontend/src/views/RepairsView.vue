<!--
  【代码分类】前端界面与交互实现（业务视图）—— 成员 4 负责
  【核心功能】报修工单全流程交互主视图：宿舍自动回填、防重复报修预警横幅、AI 智能诊断卡片、
  六状态统计与筛选分页、派单负载选择、处理/退回弹窗、双阶段图片 Blob 预览与内存释放及 1~5 星评价区。
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/format'
import {
  assignRepair,
  cancelRepair,
  checkDuplicateRepairs,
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
  getWorkerLoads,
  getWorkers,
  handleRepair,
  rejectRepair,
  remindRepair,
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
const handleImages = ref([])
const duplicateOrders = ref([])
const aiSuggestion = ref(null)
const suggesting = ref(false)
const detailImageInput = ref(null)
const detailResolveInput = ref(null)
const reportAttachments = computed(() => attachmentPreviews.value.filter((item) => item.stage !== 'RESOLVE'))
const resolveAttachments = computed(() => attachmentPreviews.value.filter((item) => item.stage === 'RESOLVE'))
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
  RETURNED: '已退回',
}

const timeSlotOptions = [
  '随时均可',
  '工作日 08:30-12:00',
  '工作日 14:00-18:00',
  '工作日 18:30-21:30',
  '周末全天',
]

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

function canRemind(row) {
  return role.value === 'STUDENT' && ['SUBMITTED', 'ASSIGNED', 'PROCESSING'].includes(row.status)
}

function canReject(row) {
  return role.value === 'WORKER' && row.status === 'ASSIGNED'
}

function formatWorkerOption(worker) {
  if (worker.activeOrders === undefined) return worker.realName
  const ratingText = worker.ratingCount > 0 && worker.avgRating != null
    ? `★${Number(worker.avgRating).toFixed(1)}`
    : '暂无评分'
  return `${worker.realName}（在途 ${worker.activeOrders} 单 · 完工 ${worker.completedOrders || 0} 单 · ${ratingText}）`
}

const submitForm = reactive({
  buildingId: null,
  roomId: null,
  title: '',
  description: '',
  category: '',
  urgency: 'NORMAL',
  contactPhone: '',
  expectedTimeSlot: '随时均可',
})
const assignForm = reactive({ workerId: null, remark: '' })
const handleForm = reactive({ handleStatus: 'PROCESSING', handleResult: '' })

async function prefillStudentDefaults() {
  if (role.value !== 'STUDENT') return
  const user = auth.user || {}
  if (!submitForm.contactPhone && user.phone) {
    submitForm.contactPhone = user.phone
  }
  if (!submitForm.buildingId && user.buildingName && buildings.value.length) {
    const matchedBuilding = buildings.value.find((item) => item.name === user.buildingName)
    if (matchedBuilding) {
      submitForm.buildingId = matchedBuilding.id
      try {
        const roomResponse = await getRooms(matchedBuilding.id)
        rooms.value = roomResponse.data || []
        if (user.roomNo) {
          const matchedRoom = rooms.value.find((item) => item.roomNo === user.roomNo)
          if (matchedRoom) {
            submitForm.roomId = matchedRoom.id
          }
        }
      } catch {
        rooms.value = []
      }
    }
  }
}

async function refreshDuplicateHint() {
  if (role.value !== 'STUDENT' || !submitForm.roomId) {
    duplicateOrders.value = []
    return
  }
  try {
    const response = await checkDuplicateRepairs(submitForm.roomId, submitForm.category)
    duplicateOrders.value = response.data || []
  } catch {
    duplicateOrders.value = []
  }
}

watch(() => [submitForm.roomId, submitForm.category], () => {
  refreshDuplicateHint()
})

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
      try {
        const loadResponse = await getWorkerLoads()
        workers.value = loadResponse.data || []
      } catch {
        const workerResponse = await getWorkers()
        workers.value = workerResponse.data || []
      }
    }
    if (role.value === 'STUDENT') {
      const buildingResponse = await getBuildings()
      buildings.value = buildingResponse.data || []
      await prefillStudentDefaults()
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
    Object.assign(submitForm, {
      buildingId: null,
      roomId: null,
      title: '',
      description: '',
      category: defaultCategory(),
      urgency: 'NORMAL',
      contactPhone: auth.user?.phone || '',
      expectedTimeSlot: '随时均可',
    })
    selectedImages.value = []
    duplicateOrders.value = []
    aiSuggestion.value = null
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

function selectHandleImages(event) {
  const chosen = Array.from(event.target.files || [])
  if (chosen.length > 5) {
    ElMessage.warning('最多选择 5 张完工图片')
    handleImages.value = chosen.slice(0, 5)
  } else {
    handleImages.value = chosen
  }
  const invalid = handleImages.value.find((file) => !['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024)
  if (invalid) {
    ElMessage.warning('仅支持 JPEG/PNG 图片，且单张不能超过 5 MB')
    handleImages.value = handleImages.value.filter((file) => ['image/jpeg', 'image/png'].includes(file.type) && file.size <= 5 * 1024 * 1024)
  }
  event.target.value = ''
}

function removeHandleImage(index) {
  handleImages.value.splice(index, 1)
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

async function uploadDetailImage(event, stage = 'REPORT') {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || !detailRepair.value) return
  if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024) {
    ElMessage.warning('仅支持 JPEG/PNG 图片，且单张不能超过 5 MB')
    return
  }
  try {
    await uploadRepairAttachment(detailRepair.value.id, file, stage)
    await loadAttachmentPreviews(detailRepair.value.id)
    ElMessage.success(stage === 'RESOLVE' ? '完工照片上传成功' : '图片上传成功')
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
  suggesting.value = true
  try {
    const response = await suggestRepair({ title: submitForm.title, description: submitForm.description })
    const suggestion = response.data || {}
    aiSuggestion.value = suggestion
    if (!submitForm.title && suggestion.title) {
      submitForm.title = suggestion.title
    }
    // 仅当智能建议的分类仍启用时才应用，避免管理员调整分类后写入无效值
    if (suggestion.category && categories.value.some((category) => category.name === suggestion.category)) {
      submitForm.category = suggestion.category
    }
    if (suggestion.urgency && ['LOW', 'NORMAL', 'HIGH'].includes(suggestion.urgency)) {
      submitForm.urgency = suggestion.urgency
    }
    if (suggestion.description) submitForm.description = suggestion.description
    if (suggestion.source === 'LLM') {
      ElMessage.success(`已通过大模型（${suggestion.model || 'AI'}）完成智能诊断与填充`)
    } else {
      ElMessage.success('已通过智能规则引擎完成分类、紧急度与描述优化')
    }
  } catch (error) {
    ElMessage.error(error?.message || '智能辅助失败')
  } finally {
    suggesting.value = false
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
  handleImages.value = []
  handleDialog.value = true
}

async function confirmHandle() {
  if (handleForm.handleStatus === 'COMPLETED' && !handleForm.handleResult.trim()) {
    ElMessage.warning('选择“已完成”时请填写维修说明')
    return
  }
  try {
    const orderId = activeRepair.value.id
    await handleRepair(orderId, { ...handleForm })
    let uploaded = 0
    for (const file of handleImages.value) {
      try {
        await uploadRepairAttachment(orderId, file, 'RESOLVE')
        uploaded += 1
      } catch (error) {
        ElMessage.warning(`处理状态已保存，但照片“${file.name}”上传失败：${error?.message || '请稍后重试'}`)
      }
    }
    if (uploaded === handleImages.value.length) {
      ElMessage.success('维修处理已记录')
    }
    handleImages.value = []
    handleDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '维修处理保存失败')
  }
}

async function confirmReject(row) {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      `请填写退回工单 ${row.orderNo} 或申请改派的原因（如工种不符、需调配专员等）：`,
      '申请改派 / 退回工单',
      {
        confirmButtonText: '确认退回',
        cancelButtonText: '取消',
        inputPlaceholder: '请输入退回原因（必填，最多 500 字）',
        inputValidator: (val) => {
          const text = String(val || '').trim()
          if (!text) return '请填写退回原因'
          if (text.length > 500) return '退回原因不能超过 500 个字符'
          return true
        },
      },
    )
    reason = result.value.trim()
  } catch {
    return
  }
  try {
    await rejectRepair(row.id, { reason })
    ElMessage.success('已退回待管理员重新派单')
    await loadData()
  } catch (error) {
    ElMessage.error(error?.message || '退回工单失败')
  }
}

async function confirmRemind(row) {
  try {
    await remindRepair(row.id)
    ElMessage.success('已向相关负责人发送催办提醒')
    await loadData()
  } catch (error) {
    ElMessage.warning(error?.message || '催办失败，请稍后重试')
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
        <el-form-item label="联系电话">
          <el-input v-model.trim="submitForm.contactPhone" maxlength="20" placeholder="便于维修师傅上门前联系" />
        </el-form-item>
        <el-form-item label="期望上门时段">
          <el-select v-model="submitForm.expectedTimeSlot" clearable placeholder="请选择方便上门的时段">
            <el-option v-for="slot in timeSlotOptions" :key="slot" :label="slot" :value="slot" />
          </el-select>
        </el-form-item>
        <div v-if="duplicateOrders.length" class="span-2 duplicate-alert-wrap">
          <el-alert
            type="warning"
            show-icon
            :closable="false"
            :title="`该房间当前已有 ${duplicateOrders.length} 条进行中的${submitForm.category ? `「${submitForm.category}」` : ''}报修（如：${duplicateOrders[0].orderNo}《${duplicateOrders[0].title}》），请确认是否为同一故障，避免重复提交。`"
          />
        </div>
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
        <div v-if="aiSuggestion" class="span-2 ai-suggestion-card">
          <div class="ai-suggestion-header">
            <strong>AI 智能报修诊断结果</strong>
            <el-tag :type="aiSuggestion.source === 'LLM' ? 'success' : 'info'" size="small">
              {{ aiSuggestion.source === 'LLM' ? `大模型实时驱动 · ${aiSuggestion.model}` : '本地规则引擎兜底' }}
            </el-tag>
          </div>
          <p v-if="aiSuggestion.troubleshootingTip" class="ai-suggestion-tip">
            <span>现场安全与初步排查建议：</span>{{ aiSuggestion.troubleshootingTip }}
          </p>
        </div>
        <div class="form-actions span-2">
          <el-button :loading="suggesting" @click="applySuggestion">AI 智能诊断与描述优化</el-button>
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
              <el-button v-if="canRemind(row)" size="small" type="warning" plain @click="confirmRemind(row)">催单</el-button>
              <el-button v-if="role === 'STUDENT' && canCancel(row)" size="small" type="danger" plain @click="confirmCancel(row)">取消</el-button>
              <el-button v-if="role === 'WORKER'" size="small" :disabled="!canHandle(row)" @click="openHandle(row)">处理</el-button>
              <el-button v-if="canReject(row)" size="small" type="warning" plain @click="confirmReject(row)">退回</el-button>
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
          <div><dt>联系电话</dt><dd>{{ detailRepair.contactPhone || '未填写' }}</dd></div>
          <div><dt>期望上门时段</dt><dd>{{ detailRepair.expectedTimeSlot || '未指定' }}</dd></div>
          <div><dt>提交时间</dt><dd>{{ formatDateTime(detailRepair.createTime, { seconds: true }) }}</dd></div>
          <div><dt>派单时间</dt><dd>{{ detailRepair.assignedTime ? formatDateTime(detailRepair.assignedTime, { seconds: true }) : '—' }}</dd></div>
          <div v-if="detailRepair.assignRemark" class="detail-wide"><dt>分配备注</dt><dd>{{ detailRepair.assignRemark }}</dd></div>
          <div class="detail-wide"><dt>标题</dt><dd>{{ detailRepair.title }}</dd></div>
          <div class="detail-wide"><dt>故障描述</dt><dd>{{ detailRepair.description }}</dd></div>
        </dl>
        <section class="detail-section">
          <div class="section-heading">
            <h4>报修故障图片</h4>
            <label
              v-if="role === 'STUDENT' && detailRepair.status === 'SUBMITTED' && reportAttachments.length < 5"
              class="upload-link"
            >
              添加故障图
              <input ref="detailImageInput" type="file" accept="image/jpeg,image/png" @change="(e) => uploadDetailImage(e, 'REPORT')">
            </label>
          </div>
          <p v-if="!reportAttachments.length" class="empty-text">暂无报修故障图片</p>
          <div v-else class="attachment-grid">
            <figure v-for="attachment in reportAttachments" :key="attachment.id">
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
        <section
          v-if="resolveAttachments.length || (role === 'WORKER' && ['ASSIGNED', 'PROCESSING', 'COMPLETED'].includes(detailRepair.status))"
          class="detail-section"
        >
          <div class="section-heading">
            <h4>维修完工照片</h4>
            <label
              v-if="role === 'WORKER' && ['ASSIGNED', 'PROCESSING', 'COMPLETED'].includes(detailRepair.status) && resolveAttachments.length < 5"
              class="upload-link"
            >
              补充完工图
              <input ref="detailResolveInput" type="file" accept="image/jpeg,image/png" @change="(e) => uploadDetailImage(e, 'RESOLVE')">
            </label>
          </div>
          <p v-if="!resolveAttachments.length" class="empty-text">暂无维修完工照片</p>
          <div v-else class="attachment-grid">
            <figure v-for="attachment in resolveAttachments" :key="attachment.id">
              <a :href="attachment.url" target="_blank" rel="noopener noreferrer">
                <img :src="attachment.url" :alt="attachment.originalName">
              </a>
              <div class="attachment-caption">
                <figcaption :title="attachment.originalName">{{ attachment.originalName }}</figcaption>
                <el-button
                  v-if="(role === 'ADMIN' || (role === 'WORKER' && ['ASSIGNED', 'PROCESSING'].includes(detailRepair.status)))"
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

    <el-dialog v-model="assignDialog" title="分配维修人员" width="460px">
      <el-select v-model="assignForm.workerId" placeholder="请选择维修人员" style="width: 100%">
        <el-option v-for="worker in workers" :key="worker.id" :label="formatWorkerOption(worker)" :value="worker.id" />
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
      <div class="handle-upload-box">
        <label class="handle-upload-label">现场处理 / 完工照片（可选，最多 5 张）</label>
        <input type="file" accept="image/jpeg,image/png" multiple @change="selectHandleImages" />
        <div v-if="handleImages.length" class="selected-image-list">
          <el-tag
            v-for="(file, index) in handleImages"
            :key="`${file.name}-${index}`"
            closable
            size="small"
            @close="removeHandleImage(index)"
          >
            {{ file.name }}
          </el-tag>
        </div>
      </div>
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
.handle-upload-box { margin-top: 12px; display: grid; gap: 6px; }
.handle-upload-label { font-size: 12.5px; color: #526a70; font-weight: 500; }
.duplicate-alert-wrap { margin-bottom: 14px; }
.ai-suggestion-card { margin-bottom: 14px; padding: 12px 14px; border: 1px solid #cce5df; border-radius: 10px; background: #f3faf8; }
.ai-suggestion-header { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px; color: #145a52; font-size: 13.5px; }
.ai-suggestion-tip { margin: 8px 0 0; color: #2b454b; font-size: 13px; line-height: 1.6; }
.ai-suggestion-tip span { font-weight: 600; color: #147a6e; }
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
