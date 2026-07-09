<template>
  <div class="admin-dashboard">
    <!-- 概览卡片 -->
    <div class="stat-cards">
      <el-card class="stat-card">
        <div class="stat-label">系统用户</div>
        <div class="stat-value">{{ dashboard.users?.total || 0 }}</div>
        <div class="stat-sub">今日活跃 {{ dashboard.users?.activeToday || 0 }}</div>
      </el-card>
      <el-card class="stat-card">
        <div class="stat-label">GPU 节点</div>
        <div class="stat-value">
          <span class="online">{{ dashboard.gpu?.onlineNodes || 0 }}</span>
          <span class="sep">/</span>
          <span>{{ dashboard.gpu?.totalNodes || 0 }}</span>
        </div>
        <div class="stat-sub">
          <span v-if="dashboard.gpu?.errorNodes" class="error">异常 {{ dashboard.gpu.errorNodes }}</span>
          <span v-else>全部正常</span>
        </div>
      </el-card>
      <el-card class="stat-card">
        <div class="stat-label">未处理告警</div>
        <div class="stat-value" :class="{ warning: dashboard.security?.unhandledAlerts > 0 }">
          {{ dashboard.security?.unhandledAlerts || 0 }}
        </div>
        <div class="stat-sub">操作失败 {{ dashboard.security?.failedOperations || 0 }} 次</div>
      </el-card>
      <el-card class="stat-card">
        <div class="stat-label">成功备份</div>
        <div class="stat-value">{{ dashboard.system?.successfulBackups || 0 }}</div>
        <div class="stat-sub">近30天</div>
      </el-card>
    </div>

    <el-row :gutter="20" style="margin-top: 20px">
      <!-- 用户角色分布 -->
      <el-col :span="12">
        <el-card>
          <template #header><span>用户角色分布</span></template>
          <div ref="roleChartRef" style="height: 240px" />
        </el-card>
      </el-col>

      <!-- GPU 厂商分布 -->
      <el-col :span="12">
        <el-card>
          <template #header><span>GPU 厂商分布</span></template>
          <div ref="vendorChartRef" style="height: 240px" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px">
      <!-- 最近操作 -->
      <el-col :span="14">
        <el-card>
          <template #header>
            <div style="display:flex;justify-content:space-between;align-items:center">
              <span>最近操作日志</span>
              <el-button text type="primary" @click="$router.push('/admin/security')">查看全部</el-button>
            </div>
          </template>
          <el-table :data="recentActivities" size="small" max-height="300">
            <el-table-column prop="username" label="用户" width="100" />
            <el-table-column prop="action" label="操作" min-width="150" show-overflow-tooltip />
            <el-table-column prop="module" label="模块" width="100" />
            <el-table-column prop="result" label="结果" width="80">
              <template #default="{ row }">
                <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'" size="small">
                  {{ row.result === 'SUCCESS' ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" width="160">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- 升级记录 -->
      <el-col :span="10">
        <el-card>
          <template #header>
            <div style="display:flex;justify-content:space-between;align-items:center">
              <span>最近升级</span>
              <el-button text type="primary" @click="$router.push('/admin/upgrade')">查看全部</el-button>
            </div>
          </template>
          <el-timeline v-if="recentUpgrades.length">
            <el-timeline-item
              v-for="item in recentUpgrades"
              :key="item.id"
              :timestamp="formatTime(item.createdAt)"
              :type="item.status === 'SUCCESS' ? 'success' : item.status === 'ROLLED_BACK' ? 'danger' : 'warning'"
            >
              {{ item.fromVersion }} → {{ item.toVersion }}
              <el-tag size="small" style="margin-left:8px">{{ statusText(item.status) }}</el-tag>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无升级记录" :image-size="60" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { adminApi } from '@/api/endpoints'
import * as echarts from 'echarts'

const dashboard = ref<Record<string, any>>({})
const recentActivities = ref<any[]>([])
const recentUpgrades = ref<any[]>([])

const roleChartRef = ref<HTMLElement>()
const vendorChartRef = ref<HTMLElement>()

function formatTime(t: string) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN')
}

function statusText(s: string) {
  const map: Record<string, string> = { SUCCESS: '成功', ROLLED_BACK: '已回滚', RUNNING: '运行中', PENDING: '待执行' }
  return map[s] || s
}

function renderRoleChart() {
  if (!roleChartRef.value) return
  const chart = echarts.init(roleChartRef.value)
  const byRole = dashboard.value.users?.byRole || {}
  const data = Object.entries(byRole).map(([name, value]) => ({
    name: { STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员', SUPER_ADMIN: '超级管理员', ACADEMIC_AFFAIRS: '教务' }[name] || name,
    value
  }))
  chart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['45%', '75%'],
      data,
      label: { formatter: '{b}\n{d}%' },
      color: ['#409EFF', '#67C23A', '#E6A23C', '#F56C6C', '#909399']
    }]
  })
}

function renderVendorChart() {
  if (!vendorChartRef.value) return
  const chart = echarts.init(vendorChartRef.value)
  const byVendor = dashboard.value.gpu?.byVendor || {}
  const data = Object.entries(byVendor).map(([name, value]) => ({ name, value }))
  chart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['45%', '75%'],
      data,
      label: { formatter: '{b}\n{d}%' },
      color: ['#409EFF', '#67C23A', '#E6A23C', '#F56C6C', '#909399']
    }]
  })
}

onMounted(async () => {
  const res = await adminApi.getDashboard()
  dashboard.value = res.data.data || {}
  recentActivities.value = dashboard.value.recentActivities || []
  recentUpgrades.value = dashboard.value.system?.recentUpgrades || []

  await nextTick()
  renderRoleChart()
  renderVendorChart()
})
</script>

<style scoped>
.admin-dashboard { padding: 20px; }
.stat-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.stat-card { text-align: center; }
.stat-label { font-size: 14px; color: #909399; margin-bottom: 8px; }
.stat-value { font-size: 32px; font-weight: 700; color: #303133; }
.stat-value .online { color: #67C23A; }
.stat-value .sep { color: #DCDFE6; margin: 0 4px; }
.stat-value.warning { color: #E6A23C; }
.stat-sub { font-size: 12px; color: #909399; margin-top: 4px; }
.stat-sub .error { color: #F56C6C; }
</style>
