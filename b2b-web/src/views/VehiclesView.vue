<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { Region, Vehicle } from '@/types'

const loading = ref(false)
const rows = ref<Vehicle[]>([])
const regions = ref<Region[]>([])
const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: 0,
  plateNumber: '',
  loadCapacityKg: 0,
  volumeCapacityM3: 0,
  equivalentCapacity: 0,
  regionId: undefined as number | undefined,
  defaultDriverId: undefined as number | undefined,
  status: 'ENABLED',
})

async function load() {
  loading.value = true
  try {
    rows.value = await api<Vehicle[]>({ url: '/api/admin/vehicles' })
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

function openCreate() {
  Object.assign(form, {
    id: 0,
    plateNumber: '',
    loadCapacityKg: 0,
    volumeCapacityM3: 0,
    equivalentCapacity: 0,
    regionId: undefined,
    defaultDriverId: undefined,
    status: 'ENABLED',
  })
  dialogVisible.value = true
}

function openEdit(row: Vehicle) {
  Object.assign(form, {
    id: row.id,
    plateNumber: row.plateNumber,
    loadCapacityKg: Number(row.loadCapacityKg || 0),
    volumeCapacityM3: Number(row.volumeCapacityM3 || 0),
    equivalentCapacity: Number(row.equivalentCapacity || 0),
    regionId: row.regionId,
    defaultDriverId: row.defaultDriverId,
    status: row.status,
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.plateNumber.trim()) {
    ElMessage.warning('请填写车牌号')
    return
  }
  saving.value = true
  try {
    const body = {
      plateNumber: form.plateNumber.trim().toUpperCase(),
      loadCapacityKg: form.loadCapacityKg,
      volumeCapacityM3: form.volumeCapacityM3,
      equivalentCapacity: form.equivalentCapacity,
      regionId: form.regionId,
      defaultDriverId: form.defaultDriverId,
      status: form.status,
    }
    if (form.id) {
      await api({ url: `/api/admin/vehicles/${form.id}`, method: 'put', data: body })
    } else {
      await api({ url: '/api/admin/vehicles', method: 'post', data: body })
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

async function toggleStatus(row: Vehicle) {
  const next = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  try {
    await api({ url: `/api/admin/vehicles/${row.id}/status`, method: 'patch', data: { status: next } })
    ElMessage.success('操作成功')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function remove(row: Vehicle) {
  try {
    await ElMessageBox.confirm(`确定删除车辆「${row.plateNumber}」？已被波次引用时会被拒绝。`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/vehicles/${row.id}`, method: 'delete' })
    ElMessage.success('已删除')
    load()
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
      <h2>车辆管理</h2>
      <el-button type="primary" @click="openCreate">新增车辆</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="plateNumber" label="车牌号" width="130" />
      <el-table-column prop="regionName" label="所属区域" width="110" />
      <el-table-column prop="driverName" label="默认司机" width="110" />
      <el-table-column prop="loadCapacityKg" label="载重(kg)" width="110" />
      <el-table-column prop="volumeCapacityM3" label="容积(m³)" width="110" />
      <el-table-column label="当量上限" width="110">
        <template #default="{ row }">{{ Number(row.equivalentCapacity || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'">{{ row.status === 'ENABLED' ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="toggleStatus(row)">{{ row.status === 'ENABLED' ? '停用' : '启用' }}</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑车辆' : '新增车辆'" width="480px">
      <el-form label-width="100px">
        <el-form-item label="车牌号" required><el-input v-model="form.plateNumber" /></el-form-item>
        <el-form-item label="载重上限kg"><el-input-number v-model="form.loadCapacityKg" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="容积上限m³"><el-input-number v-model="form.volumeCapacityM3" :min="0" :precision="3" style="width: 100%" /></el-form-item>
        <el-form-item label="当量上限"><el-input-number v-model="form.equivalentCapacity" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="所属区域">
          <el-select v-model="form.regionId" clearable placeholder="请选择" style="width: 100%">
            <el-option v-for="region in regions" :key="region.id" :label="region.name" :value="region.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="默认司机ID">
          <el-input-number v-model="form.defaultDriverId" :min="1" :precision="0" placeholder="司机员工ID，可留空" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" value="ENABLED" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
