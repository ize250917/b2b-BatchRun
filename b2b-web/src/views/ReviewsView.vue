<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/http'
import type { PageResult, ReviewRow, ReviewSummary, Vehicle } from '@/types'

const loading = ref(false)
const rows = ref<ReviewRow[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)

const vehicles = ref<Vehicle[]>([])
const summary = ref<ReviewSummary | null>(null)

const filters = reactive({
  vehicleId: undefined as number | undefined,
  rating: undefined as number | undefined,
  dateRange: [] as string[] | null,
})

const ratingOptions = [
  { label: '5 星', value: 5 },
  { label: '4 星', value: 4 },
  { label: '3 星', value: 3 },
  { label: '2 星', value: 2 },
  { label: '1 星', value: 1 },
]

function datetime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

function stars(rating: number) {
  const n = Math.max(0, Math.min(5, rating || 0))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

function tagList(tags?: string) {
  return tags ? tags.split(',').map((tag) => tag.trim()).filter(Boolean) : []
}

function countOf(star: number) {
  return Number(summary.value?.distribution?.[String(star)] || 0)
}

function percentOf(star: number) {
  const totalCount = summary.value?.totalCount || 0
  return totalCount > 0 ? Math.round((countOf(star) / totalCount) * 100) : 0
}

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<ReviewRow>>({
      url: '/api/admin/reviews',
      params: {
        page: page.value,
        size: size.value,
        vehicleId: filters.vehicleId,
        rating: filters.rating,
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

async function loadSummary() {
  try {
    summary.value = await api<ReviewSummary>({
      url: '/api/admin/reviews/summary',
      params: { vehicleId: filters.vehicleId ?? undefined },
    })
  } catch (error) {
    summary.value = null
    ElMessage.error((error as Error).message)
  }
}

async function loadVehicles() {
  try {
    vehicles.value = await api<Vehicle[]>({ url: '/api/admin/vehicles' })
  } catch {
    vehicles.value = []
  }
}

function search() {
  page.value = 1
  load()
  loadSummary()
}

function resetFilters() {
  filters.vehicleId = undefined
  filters.rating = undefined
  filters.dateRange = []
  search()
}

onMounted(() => {
  loadVehicles()
  search()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>评价管理</h2>
      <el-button @click="search">刷新</el-button>
    </div>

    <div class="summary-bar">
      <div class="summary-score">
        <div class="score">{{ Number(summary?.averageRating || 0).toFixed(2) }}</div>
        <div class="muted">
          平均分 · 共 {{ summary?.totalCount ?? 0 }} 条评价
          {{ filters.vehicleId ? '' : '（全部车辆）' }}
        </div>
      </div>
      <div class="dist">
        <div v-for="star in [5, 4, 3, 2, 1]" :key="star" class="dist-row">
          <span class="dist-label">{{ star }} 星</span>
          <div class="dist-track">
            <div class="dist-fill" :style="{ width: percentOf(star) + '%' }"></div>
          </div>
          <span class="dist-count">{{ countOf(star) }}</span>
        </div>
      </div>
    </div>

    <div class="filters">
      <el-select
        v-model="filters.vehicleId"
        placeholder="车辆"
        clearable
        filterable
        style="width: 180px"
        @change="search"
      >
        <el-option
          v-for="vehicle in vehicles"
          :key="vehicle.id"
          :label="`${vehicle.plateNumber}${vehicle.status === 'DISABLED' ? '（停用）' : ''}`"
          :value="vehicle.id"
        />
      </el-select>
      <el-select v-model="filters.rating" placeholder="评分" clearable style="width: 120px">
        <el-option v-for="item in ratingOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-date-picker
        v-model="filters.dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        start-placeholder="评价开始日期"
        end-placeholder="评价结束日期"
        style="width: 280px"
      />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="resetFilters">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column label="订单号" min-width="180">
        <template #default="{ row }">
          <span class="mono">{{ row.orderNo || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="customerName" label="商户" min-width="120" />
      <el-table-column label="车辆 / 司机" min-width="150">
        <template #default="{ row }">
          <div>{{ row.plateNumber || '-' }}</div>
          <div class="muted">{{ row.driverName || '未指定司机' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="评分" width="150">
        <template #default="{ row }">
          <span class="stars">{{ stars(row.rating) }}</span>
          <span class="muted"> {{ row.rating }} 星</span>
        </template>
      </el-table-column>
      <el-table-column label="评价内容" min-width="180">
        <template #default="{ row }">
          <span v-if="row.content">{{ row.content }}</span>
          <span v-else class="muted">无文字评价</span>
        </template>
      </el-table-column>
      <el-table-column label="标签" min-width="170">
        <template #default="{ row }">
          <template v-if="tagList(row.tags).length > 0">
            <el-tag v-for="tag in tagList(row.tags)" :key="tag" size="small" class="tag-gap">{{ tag }}</el-tag>
          </template>
          <span v-else class="muted">-</span>
        </template>
      </el-table-column>
      <el-table-column label="评价时间" width="170">
        <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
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

.summary-bar {
  display: flex;
  align-items: center;
  gap: 32px;
  flex-wrap: wrap;
  margin-bottom: 12px;
  padding: 16px 20px;
  background: #fff;
  border-radius: var(--df-radius);
  box-shadow: 0 1px 3px rgba(16, 24, 40, 0.06);
}

.summary-score {
  min-width: 150px;
}

.score {
  font-size: 34px;
  font-weight: 700;
  line-height: 1.1;
  color: #f59e0b;
}

.dist {
  flex: 1;
  min-width: 260px;
  max-width: 460px;
}

.dist-row {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 22px;
}

.dist-label {
  width: 34px;
  color: #6b7280;
  font-size: 12px;
}

.dist-track {
  flex: 1;
  height: 8px;
  background: #eef2f7;
  border-radius: 4px;
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  background: #f59e0b;
  border-radius: 4px;
}

.dist-count {
  width: 34px;
  text-align: right;
  color: #4b5563;
  font-size: 12px;
}

.stars {
  color: #f59e0b;
  letter-spacing: 1px;
}

.tag-gap {
  margin-right: 4px;
}
</style>
