<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { auth, clearAuth } from '@/auth'

const route = useRoute()
const router = useRouter()

const menus = computed(() =>
  [
    { path: '/tasks', label: '订单管理' },
    { path: '/reviews', label: '评价管理' },
    { path: '/customers', label: '客户管理' },
    { path: '/products', label: '商品管理' },
    { path: '/employees', label: '员工管理', owner: true },
    { path: '/regions', label: '区域管理' },
    { path: '/vehicles', label: '车辆管理' },
    { path: '/stock-logs', label: '库存流水' },
    { path: '/system', label: '系统设置', owner: true },
  ].filter((item) => !item.owner || auth.user?.role === 'OWNER'),
)

const title = computed(() => (route.meta.title as string) || '')

function logout() {
  ElMessageBox.confirm('确定退出登录？', '提示', { type: 'warning' })
    .then(() => {
      clearAuth()
      router.replace('/login')
    })
    .catch(() => {})
}
</script>

<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="logo">批运 · 管理端</div>
      <el-menu :default-active="route.path" router class="menu">
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          {{ item.label }}
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="title">{{ title }}</div>
        <div class="user">
          <span>{{ auth.user?.displayName }}（{{ auth.user?.role }}）</span>
          <el-button link type="primary" @click="logout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100vh;
}
.aside {
  background: #fff;
  border-right: 1px solid #e5e7eb;
}
.logo {
  height: 56px;
  display: flex;
  align-items: center;
  padding: 0 20px;
  font-size: 20px;
  font-weight: 700;
  color: var(--df-primary);
}
.menu {
  border-right: none;
}
.header {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
}
.title {
  font-size: 16px;
  font-weight: 600;
}
.user {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #4b5563;
  font-size: 13px;
}
.main {
  background: var(--df-bg);
  padding: 16px;
}
</style>
