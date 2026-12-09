<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { Region } from '@/types'

const loading = ref(false)
const rows = ref<Region[]>([])
const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: 0,
  name: '',
  depotLng: 118.8,
  depotLat: 32.06,
  sort: 0,
  status: 'ENABLED',
})

async function load() {
  loading.value = true
  try {
    rows.value = await api<Region[]>({ url: '/api/admin/regions' })
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: 0, name: '', depotLng: 118.8, depotLat: 32.06, sort: 0, status: 'ENABLED' })
  dialogVisible.value = true
}

function openEdit(row: Region) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    depotLng: Number(row.depotLng || 0),
    depotLat: Number(row.depotLat || 0),
    sort: row.sort || 0,
    status: row.status,
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写区域名称')
    return
  }
  saving.value = true
  try {
    const body = {
      name: form.name,
      depotLng: form.depotLng,
      depotLat: form.depotLat,
      sort: form.sort,
      status: form.status,
    }
    if (form.id) {
      await api({ url: `/api/admin/regions/${form.id}`, method: 'put', data: body })
    } else {
      await api({ url: '/api/admin/regions', method: 'post', data: body })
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

async function remove(row: Region) {
  try {
    await ElMessageBox.confirm(`确定删除区域「${row.name}」？被引用时会被拒绝。`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/regions/${row.id}`, method: 'delete' })
    ElMessage.success('已删除')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>区域管理</h2>
      <el-button type="primary" @click="openCreate">新增区域</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="区域名称" min-width="140" />
      <el-table-column prop="depotLng" label="仓库经度" width="120" />
      <el-table-column prop="depotLat" label="仓库纬度" width="120" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'">{{ row.status === 'ENABLED' ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑区域' : '新增区域'" width="460px">
      <el-form label-width="90px">
        <el-form-item label="区域名称" required><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="仓库经度"><el-input-number v-model="form.depotLng" :precision="6" style="width: 100%" /></el-form-item>
        <el-form-item label="仓库纬度"><el-input-number v-model="form.depotLat" :precision="6" style="width: 100%" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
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
