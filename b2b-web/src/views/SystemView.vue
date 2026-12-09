<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/http'
import type { AuditLog, PageResult, SysConfig } from '@/types'

const activeTab = ref('config')

const configs = ref<SysConfig[]>([])
const configLoading = ref(false)
const savingKey = ref('')

const auditRows = ref<AuditLog[]>([])
const auditTotal = ref(0)
const auditPage = ref(1)
const auditSize = ref(10)
const auditLoading = ref(false)
const auditFilters = reactive({ action: '', operatorId: undefined as number | undefined })
const auditDateRange = ref<string[]>([])

async function loadConfigs() {
  configLoading.value = true
  try {
    configs.value = await api<SysConfig[]>({ url: '/api/admin/sys-configs' })
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    configLoading.value = false
  }
}

async function saveConfig(row: SysConfig) {
  savingKey.value = row.configKey
  try {
    await api({ url: `/api/admin/sys-configs/${encodeURIComponent(row.configKey)}`, method: 'put', data: { value: row.configValue } })
    ElMessage.success('已保存')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    savingKey.value = ''
  }
}

async function loadAudit() {
  auditLoading.value = true
  try {
    const data = await api<PageResult<AuditLog>>({
      url: '/api/admin/audit-logs',
      params: {
        page: auditPage.value,
        size: auditSize.value,
        action: auditFilters.action || undefined,
        operatorId: auditFilters.operatorId,
        from: auditDateRange.value[0] || undefined,
        to: auditDateRange.value[1] || undefined,
      },
    })
    auditRows.value = data.records
    auditTotal.value = data.total
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    auditLoading.value = false
  }
}

function searchAudit() {
  auditPage.value = 1
  loadAudit()
}

onMounted(() => {
  loadConfigs()
  loadAudit()
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2>系统设置</h2>
    </div>

    <el-tabs v-model="activeTab">
      <el-tab-pane label="系统参数" name="config">
        <el-table v-loading="configLoading" :data="configs" border stripe>
          <el-table-column prop="configKey" label="参数键" width="220" />
          <el-table-column prop="description" label="说明" min-width="180" />
          <el-table-column label="参数值" min-width="200">
            <template #default="{ row }">
              <el-input v-model="row.configValue" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button link type="primary" :loading="savingKey === row.configKey" @click="saveConfig(row)">保存</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="操作日志" name="audit">
        <div class="filters">
          <el-input v-model="auditFilters.action" placeholder="操作类型，如 PRICE_UPDATE" clearable style="width: 220px" @keyup.enter="searchAudit" />
          <el-input-number v-model="auditFilters.operatorId" :min="1" :precision="0" placeholder="操作人ID" />
          <el-date-picker v-model="auditDateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
          <el-button type="primary" @click="searchAudit">查询</el-button>
        </div>

        <el-table v-loading="auditLoading" :data="auditRows" border stripe>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="operatorId" label="操作人ID" width="100" />
          <el-table-column prop="action" label="操作类型" width="180" />
          <el-table-column prop="entity" label="对象" width="120" />
          <el-table-column prop="targetId" label="对象ID" width="90" />
          <el-table-column prop="reason" label="原因" min-width="160" />
          <el-table-column prop="createdAt" label="时间" width="170" />
        </el-table>

        <div class="pager">
          <el-pagination
            v-model:current-page="auditPage"
            v-model:page-size="auditSize"
            :total="auditTotal"
            layout="total, prev, pager, next"
            @current-change="loadAudit"
          />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
