<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '@/api/http'
import type { Employee, PageResult } from '@/types'

const loading = ref(false)
const rows = ref<Employee[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const filters = reactive({ keyword: '', role: '', status: '' })

const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({ id: 0, name: '', username: '', phone: '', role: 'DISPATCHER', status: 'ENABLED' })

const roles = [
  { label: '店长', value: 'OWNER' },
  { label: '调度员', value: 'DISPATCHER' },
  { label: '司机', value: 'DRIVER' },
  { label: '装卸工', value: 'LOADER' },
]

async function load() {
  loading.value = true
  try {
    const data = await api<PageResult<Employee>>({
      url: '/api/admin/employees',
      params: {
        page: page.value,
        size: size.value,
        keyword: filters.keyword || undefined,
        role: filters.role || undefined,
        status: filters.status || undefined,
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

function openCreate() {
  Object.assign(form, { id: 0, name: '', username: '', phone: '', role: 'DISPATCHER', status: 'ENABLED' })
  dialogVisible.value = true
}

function openEdit(row: Employee) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    username: row.username,
    phone: row.phone || '',
    role: row.role,
    status: row.status,
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.name || !form.username || !form.role) {
    ElMessage.warning('请填写姓名、账号和角色')
    return
  }
  saving.value = true
  try {
    const body = { name: form.name, username: form.username, phone: form.phone || undefined, role: form.role, status: form.status }
    if (form.id) {
      await api({ url: `/api/admin/employees/${form.id}`, method: 'put', data: body })
    } else {
      await api({ url: '/api/admin/employees', method: 'post', data: body })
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

async function toggleStatus(row: Employee) {
  const next = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  try {
    await ElMessageBox.confirm(`确定${next === 'ENABLED' ? '启用' : '停用'}员工「${row.name}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/employees/${row.id}/status`, method: 'patch', data: { status: next } })
    ElMessage.success('操作成功')
    load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

async function resetPassword(row: Employee) {
  try {
    await ElMessageBox.confirm(`将「${row.name}」的密码重置为 123456？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api({ url: `/api/admin/employees/${row.id}/reset-password`, method: 'post' })
    ElMessage.success('密码已重置为 123456')
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>员工管理</h2>
      <el-button type="primary" @click="openCreate">新增员工</el-button>
    </div>

    <div class="filters">
      <el-input v-model="filters.keyword" placeholder="姓名 / 账号 / 手机号" clearable style="width: 210px" @keyup.enter="search" />
      <el-select v-model="filters.role" placeholder="角色" clearable style="width: 120px">
        <el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" />
      </el-select>
      <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
        <el-option label="启用" value="ENABLED" />
        <el-option label="停用" value="DISABLED" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="姓名" width="120" />
      <el-table-column prop="username" label="账号" width="130" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column label="角色" width="100">
        <template #default="{ row }">{{ roles.find((item) => item.value === row.role)?.label || row.role }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'">{{ row.status === 'ENABLED' ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="toggleStatus(row)">{{ row.status === 'ENABLED' ? '停用' : '启用' }}</el-button>
          <el-button link type="danger" @click="resetPassword(row)">重置密码</el-button>
        </template>
      </el-table-column>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑员工' : '新增员工'" width="460px">
      <el-form label-width="80px">
        <el-form-item label="姓名" required><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="账号" required><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="form.role" style="width: 100%">
            <el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" value="ENABLED" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
      </el-form>
      <p v-if="!form.id" class="form-tip">新员工默认密码为 123456。</p>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
