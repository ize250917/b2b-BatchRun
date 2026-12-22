<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { Category, PageResult, Product } from '@/types'

const loading = ref(false)
const rows = ref<Product[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const categories = ref<Category[]>([])
const filters = reactive({
  keyword: '',
  categoryId: undefined as number | undefined,
  status: '',
  lowStock: false,
})

const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: 0,
  categoryId: undefined as number | undefined,
  name: '',
  barcode: '',
  unit: '箱',
  spec: '',
  conversionRate: 1,
  minOrderQty: 1,
  stepQty: 1,
  boxWeightKg: 0,
  boxVolumeM3: 0,
  equivalentFactor: 1,
  basePrice: 0,
  stock: 0,
  warningThreshold: 0,
  status: 'ON_SALE',
})

const stockDialogVisible = ref(false)
const stockTarget = ref<Product | null>(null)
const stockForm = reactive({ delta: 0, reason: '' })
const categoryDialogVisible = ref(false)
const newCategoryName = ref('')
const newCategorySort = ref(0)

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<Product>>({
      url: '/api/admin/products',
      params: {
        page: page.value,
        size: size.value,
        keyword: filters.keyword || undefined,
        categoryId: filters.categoryId,
        status: filters.status || undefined,
        lowStock: filters.lowStock ? true : undefined,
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

async function loadCategories() {
  try {
    categories.value = await api<Category[]>({ url: '/api/admin/product-categories' })
  } catch {
    categories.value = []
  }
}

function search() {
  page.value = 1
  load()
}

function openCreate() {
  Object.assign(form, {
    id: 0,
    categoryId: undefined,
    name: '',
    barcode: '',
    unit: '箱',
    spec: '',
    conversionRate: 1,
    minOrderQty: 1,
    stepQty: 1,
    boxWeightKg: 0,
    boxVolumeM3: 0,
    equivalentFactor: 1,
    basePrice: 0,
    stock: 0,
    warningThreshold: 0,
    status: 'ON_SALE',
  })
  dialogVisible.value = true
}

function openEdit(row: Product) {
  Object.assign(form, {
    id: row.id,
    categoryId: row.categoryId,
    name: row.name,
    barcode: row.barcode || '',
    unit: row.unit || '箱',
    spec: row.spec || '',
    conversionRate: row.conversionRate || 1,
    minOrderQty: row.minOrderQty || 1,
    stepQty: row.stepQty || 1,
    boxWeightKg: row.boxWeightKg || 0,
    boxVolumeM3: row.boxVolumeM3 || 0,
    equivalentFactor: Number(row.equivalentFactor ?? 1),
    basePrice: row.basePrice,
    stock: row.stock,
    warningThreshold: row.warningThreshold || 0,
    status: row.status,
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.categoryId || !form.name) {
    ElMessage.warning('请填写分类和商品名称')
    return
  }
  saving.value = true
  try {
    const body: Record<string, unknown> = {
      categoryId: form.categoryId,
      name: form.name,
      barcode: form.barcode || undefined,
      unit: form.unit,
      spec: form.spec || undefined,
      conversionRate: form.conversionRate,
      minOrderQty: form.minOrderQty,
      stepQty: form.stepQty,
      boxWeightKg: form.boxWeightKg,
      boxVolumeM3: form.boxVolumeM3,
      equivalentFactor: form.equivalentFactor,
      basePrice: form.basePrice,
      warningThreshold: form.warningThreshold,
      status: form.status,
    }
    if (form.id) {
      await api({ url: `/api/admin/products/${form.id}`, method: 'put', data: body })
    } else {
      body.stock = form.stock
      await api({ url: '/api/admin/products', method: 'post', data: body })
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: Product) {
  const next = row.status === 'ON_SALE' ? 'OFF_SALE' : 'ON_SALE'
  try {
    await api({ url: `/api/admin/products/${row.id}/status`, method: 'patch', data: { status: next } })
    ElMessage.success('操作成功')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function copy(row: Product) {
  try {
    await api({ url: `/api/admin/products/${row.id}/copy`, method: 'post' })
    ElMessage.success('已复制为副本')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

function openStock(row: Product) {
  stockTarget.value = row
  stockForm.delta = 0
  stockForm.reason = ''
  stockDialogVisible.value = true
}

async function saveStock() {
  if (!stockTarget.value) return
  if (!stockForm.delta) {
    ElMessage.warning('请输入变动数量')
    return
  }
  if (!stockForm.reason.trim()) {
    ElMessage.warning('请填写调整原因')
    return
  }
  try {
    await api({
      url: `/api/admin/products/${stockTarget.value.id}/stock-adjust`,
      method: 'post',
      data: { delta: stockForm.delta, reason: stockForm.reason.trim() },
    })
    ElMessage.success('库存已调整')
    stockDialogVisible.value = false
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function addCategory() {
  if (!newCategoryName.value.trim()) {
    ElMessage.warning('请输入分类名称')
    return
  }
  try {
    await api({
      url: '/api/admin/product-categories',
      method: 'post',
      data: { name: newCategoryName.value.trim(), sort: newCategorySort.value },
    })
    newCategoryName.value = ''
    newCategorySort.value = 0
    ElMessage.success('已新增分类')
    loadCategories()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function renameCategory(row: Category) {
  try {
    const result = await ElMessageBox.prompt('输入新的分类名称', '编辑分类', {
      inputValue: row.name,
      inputValidator: (value) => !!value?.trim() || '名称不能为空',
    })
    await api({ url: `/api/admin/product-categories/${row.id}`, method: 'put', data: { name: result.value.trim() } })
    ElMessage.success('已修改')
    loadCategories()
  } catch (error) {
    if (error instanceof Error) ElMessage.error(error.message)
  }
}

async function deleteCategory(row: Category) {
  try {
    await ElMessageBox.confirm(`确定删除分类「${row.name}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/product-categories/${row.id}`, method: 'delete' })
    ElMessage.success('已删除')
    loadCategories()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

onMounted(() => {
  loadCategories()
  load()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>商品管理</h2>
      <div>
        <el-button @click="categoryDialogVisible = true">分类管理</el-button>
        <el-button type="primary" @click="openCreate">新增商品</el-button>
      </div>
    </div>

    <div class="filters">
      <el-input v-model="filters.keyword" placeholder="名称 / 条码" clearable style="width: 200px" @keyup.enter="search" />
      <el-select v-model="filters.categoryId" placeholder="分类" clearable style="width: 140px">
        <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.id" />
      </el-select>
      <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
        <el-option label="上架" value="ON_SALE" />
        <el-option label="下架" value="OFF_SALE" />
      </el-select>
      <el-checkbox v-model="filters.lowStock" @change="search">只看低库存</el-checkbox>
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="商品名称" min-width="150" />
      <el-table-column prop="barcode" label="条码" width="110" />
      <el-table-column prop="categoryName" label="分类" width="100" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column label="换算率" width="90">
        <template #default="{ row }">1 箱 = {{ row.conversionRate }} 件</template>
      </el-table-column>
      <el-table-column label="当量系数" width="100">
        <template #default="{ row }">{{ Number(row.equivalentFactor ?? 1).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="基础价" width="100">
        <template #default="{ row }">¥{{ Number(row.basePrice).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="库存" width="100">
        <template #default="{ row }">
          <span :class="{ 'stock-low': row.stock <= (row.warningThreshold || 0) }">{{ row.stock }}</span>
          <el-tag v-if="row.stock <= (row.warningThreshold || 0)" type="danger" size="small" style="margin-left: 4px">
            低
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="warningThreshold" label="预警值" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ON_SALE' ? 'success' : 'info'">
            {{ row.status === 'ON_SALE' ? '上架' : '下架' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="280" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="toggleStatus(row)">
            {{ row.status === 'ON_SALE' ? '下架' : '上架' }}
          </el-button>
          <el-button link type="primary" @click="openStock(row)">库存</el-button>
          <el-button link type="primary" @click="copy(row)">复制</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑商品' : '新增商品'" width="640px">
      <el-form label-width="110px">
        <el-form-item label="分类" required>
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="商品名称" required>
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="条码">
          <el-input v-model="form.barcode" />
        </el-form-item>
        <el-form-item label="单位">
          <el-input v-model="form.unit" style="width: 120px" />
        </el-form-item>
        <el-form-item label="规格">
          <el-input v-model="form.spec" />
        </el-form-item>
        <el-form-item label="换算率">
          <el-input-number v-model="form.conversionRate" :min="1" />
          <span class="form-tip" style="margin-left: 8px">1 箱 = N 件</span>
        </el-form-item>
        <el-form-item label="起订量">
          <el-input-number v-model="form.minOrderQty" :min="1" />
        </el-form-item>
        <el-form-item label="加购步长">
          <el-input-number v-model="form.stepQty" :min="1" />
        </el-form-item>
        <el-form-item label="单箱重量kg">
          <el-input-number v-model="form.boxWeightKg" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="单箱体积m³">
          <el-input-number v-model="form.boxVolumeM3" :min="0" :precision="3" />
        </el-form-item>
        <el-form-item label="当量系数">
          <el-input-number v-model="form.equivalentFactor" :min="0.01" :precision="2" :step="1" />
          <span class="form-tip" style="margin-left: 8px">小件=1、标准箱=3、大件=8</span>
        </el-form-item>
        <el-form-item label="基础价" required>
          <el-input-number v-model="form.basePrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="初始库存">
          <el-input-number v-model="form.stock" :min="0" />
        </el-form-item>
        <el-form-item label="预警阈值">
          <el-input-number v-model="form.warningThreshold" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 160px">
            <el-option label="上架" value="ON_SALE" />
            <el-option label="下架" value="OFF_SALE" />
          </el-select>
        </el-form-item>
      </el-form>
      <p v-if="form.id" class="form-tip">编辑时不直接修改库存，请使用列表中的“库存”按钮并填写原因。</p>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="stockDialogVisible" title="库存调整" width="420px">
      <el-form label-width="90px">
        <el-form-item label="商品">
          <span>{{ stockTarget?.name }}（当前库存 {{ stockTarget?.stock }}）</span>
        </el-form-item>
        <el-form-item label="变动数量" required>
          <el-input-number v-model="stockForm.delta" :precision="0" />
          <span class="form-tip" style="margin-left: 8px">可填负数</span>
        </el-form-item>
        <el-form-item label="调整原因" required>
          <el-input v-model="stockForm.reason" type="textarea" :rows="2" placeholder="例如：盘点补货 / 破损报损" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stockDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveStock">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="categoryDialogVisible" title="分类管理" width="520px">
      <div class="filters">
        <el-input v-model="newCategoryName" placeholder="新分类名称" style="width: 180px" />
        <el-input-number v-model="newCategorySort" :min="0" />
        <el-button type="primary" @click="addCategory">新增</el-button>
      </div>
      <el-table :data="categories" border size="small">
        <el-table-column prop="name" label="名称" />
        <el-table-column prop="productCount" label="商品数" width="80" />
        <el-table-column prop="sort" label="排序" width="70" />
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button link type="primary" @click="renameCategory(row)">改名</el-button>
            <el-button link type="danger" @click="deleteCategory(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>
