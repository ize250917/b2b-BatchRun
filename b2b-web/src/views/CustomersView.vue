<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { Customer, PageResult, Region } from '@/types'

const loading = ref(false)
const rows = ref<Customer[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const regions = ref<Region[]>([])
const filters = reactive({
  keyword: '',
  regionId: undefined as number | undefined,
  status: '',
  hasArrears: undefined as boolean | undefined,
})

const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: 0,
  name: '',
  contactName: '',
  phone: '',
  regionId: undefined as number | undefined,
  businessOpenTime: '08:00',
  businessCloseTime: '20:00',
  remark: '',
})

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<Customer>>({
      url: '/api/admin/customers',
      params: {
        page: page.value,
        size: size.value,
        keyword: filters.keyword || undefined,
        regionId: filters.regionId,
        status: filters.status || undefined,
        hasArrears: typeof filters.hasArrears === 'boolean' ? filters.hasArrears : undefined,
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

async function loadRegions() {
  try {
    regions.value = await api<Region[]>({ url: '/api/admin/regions' })
  } catch {
    regions.value = []
  }
}

function search() {
  page.value = 1
  load()
}

function resetFilters() {
  filters.keyword = ''
  filters.regionId = undefined
  filters.status = ''
  filters.hasArrears = undefined
  search()
}

function openCreate() {
  Object.assign(form, {
    id: 0,
    name: '',
    contactName: '',
    phone: '',
    regionId: undefined,
    businessOpenTime: '08:00',
    businessCloseTime: '20:00',
    remark: '',
  })
  dialogVisible.value = true
}

function openEdit(row: Customer) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    contactName: row.contactName || '',
    phone: row.phone,
    regionId: row.regionId,
    businessOpenTime: row.businessOpenTime || '',
    businessCloseTime: row.businessCloseTime || '',
    remark: row.remark || '',
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.name || !form.phone || !form.regionId) {
    ElMessage.warning('请填写名称、电话和区域')
    return
  }
  saving.value = true
  try {
    const body = {
      name: form.name,
      contactName: form.contactName || undefined,
      phone: form.phone,
      regionId: form.regionId,
      businessOpenTime: form.businessOpenTime || undefined,
      businessCloseTime: form.businessCloseTime || undefined,
      remark: form.remark || undefined,
    }
    if (form.id) {
      await api({ url: `/api/admin/customers/${form.id}`, method: 'put', data: body })
    } else {
      await api({ url: '/api/admin/customers', method: 'post', data: body })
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

async function toggleStatus(row: Customer) {
  const next = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  try {
    await ElMessageBox.confirm(`确定${next === 'ENABLED' ? '启用' : '停用'}客户「${row.name}」？`, '提示', {
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/customers/${row.id}/status`, method: 'patch', data: { status: next } })
    ElMessage.success('操作成功')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function resetPassword(row: Customer) {
  try {
    await ElMessageBox.confirm(`将「${row.name}」的密码重置为手机号后 6 位？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/customers/${row.id}/reset-password`, method: 'post' })
    ElMessage.success('已重置为手机号后 6 位')
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

onMounted(() => {
  loadRegions()
  load()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>客户管理</h2>
      <el-button type="primary" @click="openCreate">新增客户</el-button>
    </div>

    <div class="filters">
      <el-input v-model="filters.keyword" placeholder="名称 / 联系人 / 电话" clearable style="width: 220px" @keyup.enter="search" />
      <el-select v-model="filters.regionId" placeholder="区域" clearable style="width: 140px">
        <el-option v-for="region in regions" :key="region.id" :label="region.name" :value="region.id" />
      </el-select>
      <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
        <el-option label="启用" value="ENABLED" />
        <el-option label="停用" value="DISABLED" />
      </el-select>
      <el-select v-model="filters.hasArrears" placeholder="欠款" clearable style="width: 120px">
        <el-option label="有欠款" :value="true" />
        <el-option label="无欠款" :value="false" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="resetFilters">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="客户名称" min-width="150" />
      <el-table-column prop="contactName" label="联系人" width="110" />
      <el-table-column prop="phone" label="电话" width="130" />
      <el-table-column prop="regionName" label="区域" width="100" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'">
            {{ row.status === 'ENABLED' ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="欠款" width="80">
        <template #default="{ row }">{{ row.hasArrears ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="累计消费" width="110">
        <template #default="{ row }">¥{{ Number(row.totalSpent || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="toggleStatus(row)">
            {{ row.status === 'ENABLED' ? '停用' : '启用' }}
          </el-button>
          <el-button link type="danger" @click="resetPassword(row)">重置密码</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑客户' : '新增客户'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="客户名称" required>
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" />
        </el-form-item>
        <el-form-item label="电话" required>
          <el-input v-model="form.phone" placeholder="手机号，同时作为登录账号" />
        </el-form-item>
        <el-form-item label="区域" required>
          <el-select v-model="form.regionId" placeholder="请选择区域" style="width: 100%">
            <el-option v-for="region in regions" :key="region.id" :label="region.name" :value="region.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="营业时间">
          <el-input v-model="form.businessOpenTime" placeholder="08:00" style="width: 45%" />
          <span style="margin: 0 8px">至</span>
          <el-input v-model="form.businessCloseTime" placeholder="20:00" style="width: 45%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <p v-if="!form.id" class="form-tip">保存后将开通登录账号：用户名为手机号，默认密码为手机号后 6 位。</p>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
