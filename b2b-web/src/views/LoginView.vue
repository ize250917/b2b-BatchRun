<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '@/api/http'
import { setAuth } from '@/auth'

interface LoginResult {
  token: string
  userId: number
  role: string
  displayName: string
  mustChangePassword: boolean
}

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'admin', password: '123456' })

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const data = await api<LoginResult>({
      url: '/api/auth/login',
      method: 'post',
      data: { username: form.username, password: form.password, type: 'ADMIN' },
    })
    if (data.role !== 'OWNER' && data.role !== 'DISPATCHER') {
      ElMessage.error('该账号不是管理端角色')
      return
    }
    setAuth(data.token, {
      userId: data.userId,
      role: data.role,
      displayName: data.displayName,
      mustChangePassword: data.mustChangePassword,
    })
    await router.replace('/tasks')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <h1>批运</h1>
      <p>B端同城批量履约调度平台 · 管理端</p>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="账号">
          <el-input v-model="form.username" placeholder="admin" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="123456" @keyup.enter="submit" />
        </el-form-item>
        <el-button class="full" type="primary" :loading="loading" @click="submit">登录</el-button>
      </el-form>
      <p class="form-tip">演示账号：admin / 123456（店长）</p>
    </div>
  </div>
</template>
