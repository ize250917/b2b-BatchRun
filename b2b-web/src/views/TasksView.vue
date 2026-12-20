<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { PageResult, TaskDetail, TaskRow, Vehicle } from '@/types'

const loading = ref(false)
const rows = ref<TaskRow[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)

const filters = reactive({
  orderNo: '',
  customerName: '',
  status: '',
  dateRange: [] as string[] | null,
})

const statusLabels: Record<string, string> = {
  PENDING_PAYMENT: '待付款',
  PENDING_ASSIGN: '待分配',
  ASSIGNED: '已分车',
  PENDING_DELIVERY: '待配送（旧）',
  DELIVERING: '配送中',
  COMPLETED: '已完成',
  ABNORMAL: '异常',
  CANCELED: '已取消',
}

const statusOptions = [
  { label: '待付款', value: 'PENDING_PAYMENT' },
  { label: '待分配', value: 'PENDING_ASSIGN' },
  { label: '已分车', value: 'ASSIGNED' },
  { label: '配送中', value: 'DELIVERING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '异常', value: 'ABNORMAL' },
  { label: '已取消', value: 'CANCELED' },
  { label: '待配送（旧）', value: 'PENDING_DELIVERY' },
]

const payLabels: Record<string, string> = {
  UNPAID: '未支付',
  PAID: '已支付',
  REFUNDED: '已退款',
}

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<TaskDetail | null>(null)

const assignVisible = ref(false)
const assignSaving = ref(false)
const vehicles = ref<Vehicle[]>([])
const assignForm = reactive({
  orderId: 0,
  orderNo: '',
  vehicleId: undefined as number | undefined,
})

function statusText(status?: string) {
  return status ? statusLabels[status] || status : '-'
}

function payText(status?: string) {
  return status ? payLabels[status] || status : '-'
}

function statusTagType(status?: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  switch (status) {
    case 'COMPLETED':
      return 'success'
    case 'DELIVERING':
      return 'primary'
    case 'ABNORMAL':
      return 'danger'
    case 'CANCELED':
      return 'info'
    case 'ASSIGNED':
    case 'PENDING_ASSIGN':
    case 'PENDING_PAYMENT':
      return 'warning'
    default:
      return 'info'
  }
}

function payTagType(status?: string): 'success' | 'warning' | 'info' | 'danger' {
  if (status === 'PAID') return 'success'
  if (status === 'REFUNDED') return 'info'
  return 'warning'
}

function money(value?: number) {
  return Number(value || 0).toFixed(2)
}

function datetime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<TaskRow>>({
      url: '/api/admin/tasks',
      params: {
        page: page.value,
        size: size.value,
        orderNo: filters.orderNo || undefined,
        customerName: filters.customerName || undefined,
        status: filters.status || undefined,
        startDate: filters.dateRange?.[0] || undefined,
        endDate: filters.dateRange?.[1] || undefined,
      },
    })
    rows.value = data.records
    total.value = data.total
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function resetFilters() {
  filters.orderNo = ''
  filters.customerName = ''
  filters.status = ''
  filters.dateRange = []
  search()
}

async function openDetail(row: TaskRow) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await api<TaskDetail>({ url: `/api/admin/tasks/${row.id}` })
  } catch (error) {
    ElMessage.error((error as Error).message)
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

async function reloadDetail() {
  if (!detailVisible.value || !detail.value) return
  try {
    detail.value = await api<TaskDetail>({ url: `/api/admin/tasks/${detail.value.task.id}` })
  } catch {
    // 列表刷新已经提示过，这里不重复弹错
  }
}

async function updateStatus(row: TaskRow, toStatus: string, reason?: string) {
  try {
    await api({
      url: `/api/admin/tasks/${row.id}/status`,
      method: 'patch',
      data: { toStatus, reason },
    })
    ElMessage.success('状态已更新')
    await load()
    await reloadDetail()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function confirmStatus(row: TaskRow, toStatus: string, label: string) {
  try {
    await ElMessageBox.confirm(`确定将订单「${row.orderNo}」改为「${label}」？`, '提示', {
      type: 'warning',
    })
  } catch {
    return
  }
  await updateStatus(row, toStatus)
}

async function promptStatus(row: TaskRow, toStatus: string, label: string) {
  try {
    const { value } = await ElMessageBox.prompt(`请输入${label}原因`, `${label}原因`, {
      inputValidator: (input) => (input && input.trim() ? true : '原因不能为空'),
    })
    await updateStatus(row, toStatus, value)
  } catch {
    // 用户取消
  }
}

function canAssign(row: TaskRow) {
  return row.status === 'PENDING_ASSIGN' || row.status === 'PENDING_DELIVERY'
}

function canAbnormal(row: TaskRow) {
  return ['PENDING_ASSIGN', 'ASSIGNED', 'DELIVERING'].includes(row.status)
}

function canCancel(row: TaskRow) {
  return ['PENDING_PAYMENT', 'PENDING_ASSIGN'].includes(row.status)
}

async function loadVehicles() {
  try {
    const data = await api<Vehicle[]>({ url: '/api/admin/vehicles' })
    vehicles.value = data.filter((vehicle) => vehicle.status === 'ENABLED')
  } catch {
    vehicles.value = []
  }
}

async function openAssign(row: TaskRow) {
  assignForm.orderId = row.id
  assignForm.orderNo = row.orderNo
  assignForm.vehicleId = undefined
  assignVisible.value = true
  await loadVehicles()
}

async function submitAssign() {
  if (!assignForm.vehicleId) {
    ElMessage.warning('请选择车辆')
    return
  }
  assignSaving.value = true
  try {
    await api({
      url: `/api/admin/tasks/${assignForm.orderId}/assign`,
      method: 'post',
      data: { vehicleId: assignForm.vehicleId },
    })
    ElMessage.success('分车成功')
    assignVisible.value = false
    await load()
    await reloadDetail()
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    assignSaving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>订单管理</h2>
      <el-button @click="load">刷新</el-button>
    </div>

    <div class="filters">
      <el-input
        v-model="filters.orderNo"
        placeholder="订单号"
        clearable
        style="width: 190px"
        @keyup.enter="search"
      />
      <el-input
        v-model="filters.customerName"
        placeholder="商户名称"
        clearable
        style="width: 170px"
        @keyup.enter="search"
      />
      <el-select v-model="filters.status" placeholder="订单状态" clearable style="width: 140px">
        <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-date-picker
        v-model="filters.dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        start-placeholder="下单开始日期"
        end-placeholder="下单结束日期"
        style="width: 280px"
      />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="resetFilters">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column label="订单号" min-width="190">
        <template #default="{ row }">
          <span class="mono">{{ row.orderNo }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="customerName" label="商户" min-width="130" />
      <el-table-column label="联系人" width="130">
        <template #default="{ row }">
          <div>{{ row.contactName || '-' }}</div>
          <div class="muted">{{ row.contactPhone || '' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="订单状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="支付状态" width="100">
        <template #default="{ row }">
          <el-tag :type="payTagType(row.payStatus)">{{ payText(row.payStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="deliveryDate" label="配送日期" width="120" />
      <el-table-column label="总金额" width="110">
        <template #default="{ row }">¥{{ money(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column label="当量" width="90">
        <template #default="{ row }">{{ Number(row.equivalentTotal || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="批次 / 车辆" min-width="150">
        <template #default="{ row }">
          <div v-if="row.waveNo">{{ row.waveNo }}</div>
          <div v-if="row.plateNumber" class="muted">{{ row.plateNumber }}</div>
          <span v-if="!row.waveNo" class="muted">未分车</span>
        </template>
      </el-table-column>
      <el-table-column label="下单时间" width="165">
        <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-if="canAssign(row)" link type="success" @click="openAssign(row)">分车</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="search"
      />
    </div>

    <el-drawer v-model="detailVisible" title="订单详情" size="62%" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-actions">
            <el-button
              v-if="detail.task.status === 'ASSIGNED'"
              type="primary"
              @click="confirmStatus(detail.task, 'DELIVERING', '发车')"
            >发车</el-button>
            <el-button
              v-if="detail.task.status === 'DELIVERING'"
              type="success"
              @click="confirmStatus(detail.task, 'COMPLETED', '完成')"
            >完成</el-button>
            <el-button
              v-if="canAssign(detail.task)"
              type="success"
              @click="openAssign(detail.task)"
            >手工分车</el-button>
            <el-button
              v-if="canAbnormal(detail.task)"
              type="warning"
              @click="promptStatus(detail.task, 'ABNORMAL', '异常')"
            >异常</el-button>
            <el-button
              v-if="detail.task.status === 'ABNORMAL'"
              type="warning"
              @click="promptStatus(detail.task, 'PENDING_ASSIGN', '改派')"
            >改派</el-button>
            <el-button
              v-if="canCancel(detail.task)"
              type="danger"
              @click="promptStatus(detail.task, 'CANCELED', '取消')"
            >取消</el-button>
          </div>

          <el-descriptions :column="2" border>
            <el-descriptions-item label="订单号">
              <span class="mono">{{ detail.task.orderNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="商户">{{ detail.task.customerName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="联系人">{{ detail.task.contactName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ detail.task.contactPhone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="收货地址" :span="2">{{ detail.task.addressSnapshot || '-' }}</el-descriptions-item>
            <el-descriptions-item label="订单状态">
              <el-tag :type="statusTagType(detail.task.status)">{{ statusText(detail.task.status) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="支付状态">
              <el-tag :type="payTagType(detail.task.payStatus)">{{ payText(detail.task.payStatus) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="配送日期">{{ detail.task.deliveryDate || '-' }}</el-descriptions-item>
            <el-descriptions-item label="预约时间">
              {{ datetime(detail.task.appointmentStart) }} ~ {{ datetime(detail.task.appointmentEnd) }}
            </el-descriptions-item>
            <el-descriptions-item label="总金额">¥{{ money(detail.task.totalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="总当量">{{ Number(detail.task.equivalentTotal || 0).toFixed(2) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ detail.task.remark || '-' }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.task.cancelReason" label="取消原因" :span="2">
              {{ detail.task.cancelReason }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.task.abnormalReason" label="异常原因" :span="2">
              {{ detail.task.abnormalReason }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="detail-section">
            <h4>商品明细</h4>
            <el-table :data="detail.items" border size="small">
              <el-table-column prop="productName" label="商品" min-width="160" />
              <el-table-column prop="spec" label="规格" width="120" />
              <el-table-column label="单价" width="100">
                <template #default="{ row }">¥{{ money(row.unitPrice) }}</template>
              </el-table-column>
              <el-table-column prop="quantity" label="数量" width="80" />
              <el-table-column label="金额" width="100">
                <template #default="{ row }">¥{{ money(row.amount) }}</template>
              </el-table-column>
              <el-table-column label="当量" width="90">
                <template #default="{ row }">{{ Number(row.equivalentTotal || 0).toFixed(2) }}</template>
              </el-table-column>
            </el-table>
          </div>

          <div class="detail-section">
            <h4>状态时间轴</h4>
            <el-timeline v-if="detail.statusLogs.length > 0">
              <el-timeline-item
                v-for="log in detail.statusLogs"
                :key="log.id"
                :timestamp="datetime(log.createdAt)"
                placement="top"
              >
                <div class="timeline-title">{{ statusText(log.fromStatus) }} → {{ statusText(log.toStatus) }}</div>
                <div class="timeline-meta">
                  {{ log.operatorName || '系统' }}{{ log.remark ? ' · ' + log.remark : '' }}
                </div>
              </el-timeline-item>
            </el-timeline>
            <div v-else class="muted">暂无状态记录</div>
          </div>

          <div v-if="detail.wave" class="detail-section">
            <h4>批次 / 车辆</h4>
            <el-descriptions :column="3" border>
              <el-descriptions-item label="批次号">{{ detail.wave.waveNo }}</el-descriptions-item>
              <el-descriptions-item label="批次状态">{{ detail.wave.status }}</el-descriptions-item>
              <el-descriptions-item label="配送日期">{{ detail.wave.deliveryDate || '-' }}</el-descriptions-item>
              <el-descriptions-item label="车牌">{{ detail.wave.plateNumber || '-' }}</el-descriptions-item>
              <el-descriptions-item label="司机">{{ detail.wave.driverName || '未指定' }}</el-descriptions-item>
              <el-descriptions-item label="订单数">{{ detail.wave.orderCount ?? 0 }}</el-descriptions-item>
            </el-descriptions>
          </div>

          <div v-if="detail.review" class="detail-section">
            <h4>评价</h4>
            <el-descriptions :column="3" border>
              <el-descriptions-item label="评分">
                <el-rate :model-value="detail.review.rating" disabled />
                <span class="muted">{{ detail.review.rating }} 星</span>
              </el-descriptions-item>
              <el-descriptions-item label="评价时间">{{ datetime(detail.review.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="标签">{{ detail.review.tags || '-' }}</el-descriptions-item>
              <el-descriptions-item label="评价内容" :span="3">
                {{ detail.review.content || '（无文字评价）' }}
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </template>
        <div v-else-if="!detailLoading" class="muted">加载失败或订单不存在</div>
      </div>
    </el-drawer>

    <el-dialog v-model="assignVisible" title="手工分车" width="460px">
      <el-form label-width="90px">
        <el-form-item label="订单号">
          <span class="mono">{{ assignForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="车辆" required>
          <el-select v-model="assignForm.vehicleId" placeholder="请选择启用车辆" style="width: 100%">
            <el-option
              v-for="vehicle in vehicles"
              :key="vehicle.id"
              :label="`${vehicle.plateNumber} · ${vehicle.driverName || '无默认司机'}`"
              :value="vehicle.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="form-tip">不单独选司机时使用车辆默认司机；默认司机为空也可以分车。</p>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="assignSaving" @click="submitAssign">确认分车</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.mono {
  font-family: Consolas, "SFMono-Regular", monospace;
}

.muted {
  color: #6b7280;
  font-size: 12px;
}

.detail-body {
  min-height: 200px;
}

.detail-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.detail-section {
  margin-top: 22px;
}

.detail-section h4 {
  margin: 0 0 10px;
  font-size: 15px;
}

.timeline-title {
  font-weight: 600;
}

.timeline-meta {
  margin-top: 2px;
  color: #6b7280;
  font-size: 12px;
}
</style>
