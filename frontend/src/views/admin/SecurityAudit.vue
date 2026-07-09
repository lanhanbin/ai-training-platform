<template>
  <div class="security-audit">
    <el-tabs v-model="activeTab">
      <!-- 操作日志 -->
      <el-tab-pane label="操作日志" name="logs">
        <div class="toolbar">
          <el-input v-model="logFilters.username" placeholder="用户名" clearable style="width:160px" />
          <el-select v-model="logFilters.module" placeholder="模块" clearable style="width:140px;margin-left:12px">
            <el-option label="用户管理" value="user" />
            <el-option label="课程管理" value="course" />
            <el-option label="实验管理" value="experiment" />
            <el-option label="GPU管理" value="gpu" />
            <el-option label="系统配置" value="system" />
            <el-option label="安全审计" value="security" />
          </el-select>
          <el-select v-model="logFilters.result" placeholder="结果" clearable style="width:100px;margin-left:12px">
            <el-option label="成功" value="SUCCESS" />
            <el-option label="失败" value="FAILED" />
          </el-select>
          <el-date-picker v-model="logDateRange" type="datetimerange" range-separator="至" start-placeholder="开始" end-placeholder="结束" style="margin-left:12px;width:340px" />
          <el-button type="primary" style="margin-left:12px" @click="searchLogs">查询</el-button>
        </div>
        <el-card style="margin-top:16px">
          <el-table :data="logs" v-loading="logLoading" stripe max-height="500">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="username" label="用户" width="100" />
            <el-table-column prop="userRole" label="角色" width="90">
              <template #default="{ row }">{{ roleLabel(row.userRole) }}</template>
            </el-table-column>
            <el-table-column prop="action" label="操作" min-width="160" show-overflow-tooltip />
            <el-table-column prop="module" label="模块" width="90" />
            <el-table-column prop="result" label="结果" width="80">
              <template #default="{ row }">
                <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'" size="small">
                  {{ row.result === 'SUCCESS' ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="ipAddress" label="IP" width="130" />
            <el-table-column prop="createdAt" label="时间" width="160">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="70">
              <template #default="{ row }">
                <el-button text type="primary" size="small" @click="showLogDetail(row)">详情</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-model:current-page="logPage"
            :page-size="20"
            :total="logTotal"
            layout="total, prev, pager, next"
            style="margin-top:16px;justify-content:flex-end"
            @current-change="searchLogs"
          />
        </el-card>
      </el-tab-pane>

      <!-- 安全告警 -->
      <el-tab-pane label="安全告警" name="alerts">
        <div class="alert-stats" v-if="alertStats">
          <el-tag type="danger" size="large">未处理: {{ alertStats.totalUnhandled }}</el-tag>
          <span v-for="item in (alertStats as any).bySeverity" :key="item[0]" style="margin-left:12px">
            <el-tag :type="item[0] === 'CRITICAL' ? 'danger' : item[0] === 'HIGH' ? 'warning' : item[0] === 'MEDIUM' ? '' : 'info'" size="small">
              {{ item[0] }}: {{ item[1] }}
            </el-tag>
          </span>
        </div>
        <el-card style="margin-top:16px">
          <el-table :data="alerts" v-loading="alertLoading" stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="alertType" label="类型" width="140">
              <template #default="{ row }">
                <el-tag :type="alertTypeTag(row.alertType)" size="small">{{ alertTypeLabel(row.alertType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="severity" label="严重程度" width="90">
              <template #default="{ row }">
                <el-tag :type="String(row.severity) === 'CRITICAL' ? 'danger' : String(row.severity) === 'HIGH' ? 'warning' : String(row.severity) === 'MEDIUM' ? '' : 'info'" size="small">{{ row.severity }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="description" label="描述" min-width="250" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="时间" width="160">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column prop="isHandled" label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.isHandled ? 'success' : 'danger'" size="small">{{ row.isHandled ? '已处理' : '未处理' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button v-if="!row.isHandled" text type="primary" size="small" @click="handleAlert(row.id)">标记处理</el-button>
                <span v-else style="color:#909399;font-size:12px">{{ formatTime(row.handledAt) }}</span>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-model:current-page="alertPage"
            :page-size="20"
            :total="alertTotal"
            layout="total, prev, pager, next"
            style="margin-top:16px;justify-content:flex-end"
            @current-change="loadAlerts"
          />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 日志详情对话框 -->
    <el-dialog v-model="showLogDetailDialog" title="操作日志详情" width="560px">
      <el-descriptions :column="2" border v-if="selectedLog">
        <el-descriptions-item label="ID">{{ selectedLog.id }}</el-descriptions-item>
        <el-descriptions-item label="用户">{{ selectedLog.username }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ roleLabel(selectedLog.userRole) }}</el-descriptions-item>
        <el-descriptions-item label="操作">{{ selectedLog.action }}</el-descriptions-item>
        <el-descriptions-item label="模块">{{ selectedLog.module }}</el-descriptions-item>
        <el-descriptions-item label="目标类型">{{ selectedLog.targetType }}</el-descriptions-item>
        <el-descriptions-item label="IP">{{ selectedLog.ipAddress }}</el-descriptions-item>
        <el-descriptions-item label="结果">
          <el-tag :type="selectedLog.result === 'SUCCESS' ? 'success' : 'danger'" size="small">{{ selectedLog.result }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="时间" :span="2">{{ formatTime(selectedLog.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="详情" :span="2">
          <pre style="max-height:200px;overflow:auto;font-size:12px">{{ JSON.stringify(JSON.parse(selectedLog.detail || '{}'), null, 2) }}</pre>
        </el-descriptions-item>
        <el-descriptions-item v-if="selectedLog.errorMessage" label="错误信息" :span="2">
          <span style="color:#F56C6C">{{ selectedLog.errorMessage }}</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/endpoints'

const activeTab = ref('logs')

// --- 操作日志 ---
const logFilters = ref({ username: '', module: '', result: '' })
const logDateRange = ref<[Date, Date] | null>(null)
const logs = ref<any[]>([])
const logLoading = ref(false)
const logPage = ref(1)
const logTotal = ref(0)
const showLogDetailDialog = ref(false)
const selectedLog = ref<any>(null)

// --- 安全告警 ---
const alerts = ref<any[]>([])
const alertLoading = ref(false)
const alertPage = ref(1)
const alertTotal = ref(0)
const alertStats = ref<any>(null)

function formatTime(t: string) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN')
}

function roleLabel(r: string) {
  const m: Record<string, string> = { SUPER_ADMIN: '超管', ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生', ACADEMIC_AFFAIRS: '教务' }
  return m[r] || r
}

function alertTypeLabel(t: string) {
  const m: Record<string, string> = { UNUSUAL_LOGIN: '异常登录', IP_CHANGE: 'IP变更', BRUTE_FORCE: '暴力破解', PERMISSION_ESCALATION: '权限提升' }
  return m[t] || t
}

function alertTypeTag(t: string) {
  const m: Record<string, string> = { UNUSUAL_LOGIN: 'warning', IP_CHANGE: '', BRUTE_FORCE: 'danger', PERMISSION_ESCALATION: 'danger' }
  return m[t] || ''
}

async function searchLogs() {
  logLoading.value = true
  try {
    const params: any = { page: logPage.value - 1, size: 20 }
    if (logFilters.value.username) params.username = logFilters.value.username
    if (logFilters.value.module) params.module = logFilters.value.module
    if (logFilters.value.result) params.result = logFilters.value.result
    if (logDateRange.value) {
      params.startTime = logDateRange.value[0].toISOString()
      params.endTime = logDateRange.value[1].toISOString()
    }
    const res = await adminApi.getAuditLogs(params)
    const data = res.data as any
    logs.value = data.data?.content || data.content || []
    logTotal.value = data.data?.totalElements || data.totalElements || 0
  } finally {
    logLoading.value = false
  }
}

function showLogDetail(row: any) {
  selectedLog.value = row
  showLogDetailDialog.value = true
}

async function loadAlerts() {
  alertLoading.value = true
  try {
    const res = await adminApi.getSecurityAlerts({ page: alertPage.value - 1, size: 20 })
    const data = res.data as any
    alerts.value = data.data?.content || data.content || []
    alertTotal.value = data.data?.totalElements || data.totalElements || 0
  } finally {
    alertLoading.value = false
  }
}

async function handleAlert(id: number) {
  await adminApi.handleAlert(id)
  ElMessage.success('告警已标记为处理')
  loadAlerts()
}

async function loadAlertStats() {
  const res = await adminApi.getSecurityStats()
  alertStats.value = res.data.data
}

onMounted(() => {
  searchLogs()
  loadAlerts()
  loadAlertStats()
})
</script>

<style scoped>
.security-audit { padding: 20px; }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 4px; }
.alert-stats { display: flex; align-items: center; margin-top: 12px; }
</style>
