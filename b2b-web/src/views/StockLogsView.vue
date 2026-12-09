<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/http'
import type { PageResult, Product, StockLog } from '@/types'

const loading = ref(false)
const rows = ref<StockLog[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const products = ref<Product[]>([])
const filters = reactive({ productId: undefined as number | undefined, type: '' })
const dateRange = ref<string[]>([])

const types = [
  { label: '手工调整', value: 'ADJUST' },
  { label: '下单扣减', value: 'ORDER' },
  { label: '取消回补', value: 'CANCEL' },
  { label: '盘点', value: 'STOCKTAKE' },
  { label: '补货', value: 'RESTOCK' },
]

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<StockLog>>({
      url: '/api/admin/stock-logs',
      params: {
        page: page.value,
        size: size.value,
        productId: filters.productId,
        type: filters.type || undefined,
        from: dateRange.value[0] || undefined,
        to: dateRange.value[1] || undefined,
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

async function loadProducts() {
  try {
    const data = await api<PageResult<Product>>({ url: '/api/admin/products', params: { page: 1, size: 100 } })
    products.value = data.records
  } catch {
    products.value = []
  }
}

function search() {
  page.value = 1
  load()
}

onMounted(() => {
  loadProducts()
  load()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>库存流水</h2>
    </div>

    <div class="filters">
      <el-select v-model="filters.productId" placeholder="商品" clearable filterable style="width: 220px">
        <el-option v-for="product in products" :key="product.id" :label="product.name" :value="product.id" />
      </el-select>
      <el-select v-model="filters.type" placeholder="类型" clearable style="width: 140px">
        <el-option v-for="type in types" :key="type.value" :label="type.label" :value="type.value" />
      </el-select>
      <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="productName" label="商品" min-width="140" />
      <el-table-column prop="type" label="类型" width="100" />
      <el-table-column prop="delta" label="变动" width="80" />
      <el-table-column prop="beforeStock" label="变动前" width="90" />
      <el-table-column prop="afterStock" label="变动后" width="90" />
      <el-table-column prop="reason" label="原因" min-width="140" />
      <el-table-column prop="relatedNo" label="关联单号" width="160" />
      <el-table-column prop="operatorName" label="操作人" width="110" />
      <el-table-column prop="createdAt" label="时间" width="170" />
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </div>
</template>
