<template>
  <div class="gpu-resource-pool">
    <!-- 页面标题 -->
    <div class="page-header">
      <div class="header-left">
        <h2>GPU 资源池管理</h2>
        <el-tag :type="healthStatusType" size="small" class="health-tag">
          {{ healthStatusText }}
        </el-tag>
      </div>
      <div class="header-actions">
        <el-switch v-model="autoRefresh" active-text="自动刷新" size="small" />
        <el-button type="primary" @click="showRegisterDialog">
          <el-icon><Plus /></el-icon>注册节点
        </el-button>
        <el-button @click="refreshAll" :loading="loading">
          <el-icon><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <!-- 概览卡片 -->
    <el-row :gutter="16" class="overview-cards">
      <el-col :span="6">
        <div class="stat-card total">
          <div class="stat-value">{{ overview.totalNodes }}</div>
          <div class="stat-label">节点总数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card online">
          <div class="stat-value">{{ overview.onlineNodes }}</div>
          <div class="stat-label">在线节点</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card offline">
          <div class="stat-value">{{ overview.offlineNodes }}</div>
          <div class="stat-label">离线节点</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card error">
          <div class="stat-value">{{ overview.unresolvedFailures }}</div>
          <div class="stat-label">未解决故障</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <!-- 节点列表 -->
      <el-col :span="18">
        <el-card class="node-list-card" shadow="never">
          <template #header>
            <div class="card-header">
              <span>GPU 节点列表</span>
              <el-input v-model="filterText" placeholder="搜索节点名/IP" size="small" style="width: 220px" clearable />
            </div>
          </template>

          <el-table
            :data="filteredNodes"
            v-loading="loading"
            stripe
            :row-class-name="nodeRowClass"
            @expand-change="onExpand"
          >
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="expand-detail">
                  <div class="detail-info">
                    <el-descriptions :column="3" size="small" border>
                      <el-descriptions-item label="节点名称">{{ row.nodeName }}</el-descriptions-item>
                      <el-descriptions-item label="主机 IP">{{ row.hostIp }}</el-descriptions-item>
                      <el-descriptions-item label="GPU 厂商">{{ vendorLabel(row.gpuVendor) }}</el-descriptions-item>
                      <el-descriptions-item label="GPU 型号">{{ row.gpuModel }}</el-descriptions-item>
                      <el-descriptions-item label="GPU 数量">{{ row.gpuCount }} 张</el-descriptions-item>
                      <el-descriptions-item label="总显存">{{ row.totalMemoryGb }} GB</el-descriptions-item>
                      <el-descriptions-item label="驱动版本">{{ row.driverVersion || '-' }}</el-descriptions-item>
                      <el-descriptions-item label="SDK 版本">{{ row.cudaVersion || '-' }}</el-descriptions-item>
                      <el-descriptions-item label="机架位置">{{ row.rackLocation || '-' }}</el-descriptions-item>
                    </el-descriptions>

                    <!-- 单卡指标 -->
                    <div v-if="row.metrics && row.metrics.length" class="per-gpu-metrics">
                      <h4>单卡实时指标</h4>
                      <div class="gpu-card-grid">
                        <div v-for="m in row.metrics" :key="m.gpuIndex" class="gpu-metric-card">
                          <div class="gpu-card-header">
                            <span class="gpu-index">GPU {{ m.gpuIndex }}</span>
                            <el-tag :type="utilizationTag(m.utilizationPct)" size="small">
                              {{ m.utilizationPct }}%
                            </el-tag>
                          </div>
                          <div class="gpu-card-body">
                            <div class="metric-row">
                              <span>利用率</span>
                              <el-progress
                                :percentage="m.utilizationPct"
                                :color="utilizationColor(m.utilizationPct)"
                                :stroke-width="6"
                              />
                            </div>
                            <div class="metric-row">
                              <span>显存</span>
                              <span class="metric-value">
                                {{ formatMb(m.memoryUsedMb) }} / {{ formatMb(m.memoryTotalMb) }}
                              </span>
                            </div>
                            <div class="metric-row">
                              <span>温度</span>
                              <span :class="{ 'temp-high': m.temperatureC > 80 }">{{ m.temperatureC }}°C</span>
                            </div>
                          </div>
                        </div>
                      </div>
                    </div>
                    <div v-else class="no-metrics">
                      <el-empty description="暂无指标数据" :image-size="60" />
                    </div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="nodeName" label="节点名称" min-width="140">
              <template #default="{ row }">
                <div class="node-name-cell">
                  <span :class="['status-dot', row.status?.toLowerCase()]"></span>
                  <span>{{ row.nodeName }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="gpuVendor" label="厂商" width="90">
              <template #default="{ row }">
                <el-tag :type="vendorTagType(row.gpuVendor)" size="small">{{ vendorLabel(row.gpuVendor) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="gpuModel" label="型号" width="130" />
            <el-table-column prop="gpuCount" label="数量" width="60" />
            <el-table-column label="平均利用率" width="120">
              <template #default="{ row }">
                <div v-if="row.metrics && row.metrics.length" class="util-cell">
                  <el-progress :percentage="avgUtilization(row)" :stroke-width="6" :show-text="false"
                    :color="utilizationColor(avgUtilization(row))" style="width: 70px" />
                  <span class="util-text">{{ avgUtilization(row) }}%</span>
                </div>
                <span v-else class="no-data">-</span>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)" size="small" effect="dark">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最后心跳" width="120">
              <template #default="{ row }">
                <span :class="{ 'stale-heartbeat': isStale(row) }">
                  {{ formatTime(row.lastHeartbeat) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="editNode(row)">编辑</el-button>
                <el-popconfirm title="确定删除该节点？" @confirm="deleteNode(row.id)">
                  <template #reference>
                    <el-button link type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- 右侧面板 -->
      <el-col :span="6">
        <!-- 厂商分布 -->
        <el-card class="side-card" shadow="never">
          <template #header><span>厂商分布</span></template>
          <div class="vendor-chart">
            <div v-for="item in overview.byVendor" :key="item.vendor" class="vendor-bar">
              <el-tag :type="vendorTagType(item.vendor)" size="small">{{ vendorLabel(item.vendor) }}</el-tag>
              <div class="bar-wrapper">
                <div class="bar-fill" :style="{ width: barWidth(item.count) }"></div>
              </div>
              <span class="bar-count">{{ item.count }}</span>
            </div>
            <div v-if="!overview.byVendor?.length" class="no-vendor">
              <el-empty description="暂无 GPU 节点" :image-size="50" />
            </div>
          </div>
        </el-card>

        <!-- 系统健康 -->
        <el-card class="side-card" shadow="never">
          <template #header><span>系统健康</span></template>
          <div class="health-panel">
            <div class="health-item">
              <span>告警阈值设定</span>
            </div>
            <el-descriptions :column="1" size="small" border>
              <el-descriptions-item label="利用率告警">≥ 90%</el-descriptions-item>
              <el-descriptions-item label="温度告警">≥ 85°C</el-descriptions-item>
              <el-descriptions-item label="显存告警">≥ 95%</el-descriptions-item>
              <el-descriptions-item label="心跳超时">5 分钟</el-descriptions-item>
            </el-descriptions>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 注册/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEditing ? '编辑 GPU 节点' : '注册 GPU 节点'"
      width="500px"
      destroy-on-close
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-form-item label="节点名称" prop="nodeName">
          <el-input v-model="form.nodeName" placeholder="例: gpu-node-01" />
        </el-form-item>
        <el-form-item label="主机 IP" prop="hostIp">
          <el-input v-model="form.hostIp" placeholder="例: 10.0.1.100" />
        </el-form-item>
        <el-form-item label="GPU 厂商" prop="gpuVendor">
          <el-select v-model="form.gpuVendor" placeholder="选择厂商">
            <el-option label="NVIDIA" value="NVIDIA" />
            <el-option label="华为昇腾 (Ascend)" value="ASCEND" />
            <el-option label="壁仞科技 (Biren)" value="BIREN" />
            <el-option label="寒武纪 (Cambricon)" value="CAMBRICON" />
          </el-select>
        </el-form-item>
        <el-form-item label="GPU 型号" prop="gpuModel">
          <el-input v-model="form.gpuModel" placeholder="例: A100 / Ascend 910B" />
        </el-form-item>
        <el-form-item label="GPU 数量" prop="gpuCount">
          <el-input-number v-model="form.gpuCount" :min="1" :max="32" />
        </el-form-item>
        <el-form-item label="总显存 (GB)" prop="totalMemoryGb">
          <el-input-number v-model="form.totalMemoryGb" :min="1" :precision="2" :step="8" />
        </el-form-item>
        <el-form-item label="驱动版本">
          <el-input v-model="form.driverVersion" placeholder="例: 535.129.03" />
        </el-form-item>
        <el-form-item label="机架位置">
          <el-input v-model="form.rackLocation" placeholder="例: Rack-A-03" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting">
          {{ isEditing ? '保存' : '注册' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { gpuApi, type GpuNode, type GpuNodeWithMetrics, type GpuPoolOverview } from '@/api/endpoints'
import type { ApiResponse } from '@/types/auth'

// ==================== 数据 ====================
const loading = ref(false)
const submitting = ref(false)
const autoRefresh = ref(true)
const filterText = ref('')
const nodes = ref<GpuNodeWithMetrics[]>([])
const expandedRows = ref<Set<number>>(new Set())

const overview = reactive<GpuPoolOverview>({
  totalNodes: 0,
  onlineNodes: 0,
  offlineNodes: 0,
  errorNodes: 0,
  byVendor: [],
  unresolvedFailures: 0,
})

// ==================== 对话框 ====================
const dialogVisible = ref(false)
const isEditing = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref()
const form = reactive({
  nodeName: '',
  hostIp: '',
  gpuVendor: 'NVIDIA' as string,
  gpuModel: '',
  gpuCount: 1,
  totalMemoryGb: 24,
  driverVersion: '',
  rackLocation: '',
})

const rules = {
  nodeName: [{ required: true, message: '请输入节点名称', trigger: 'blur' }],
  hostIp: [{ required: true, message: '请输入 IP 地址', trigger: 'blur' }],
  gpuVendor: [{ required: true, message: '请选择厂商', trigger: 'change' }],
  gpuModel: [{ required: true, message: '请输入 GPU 型号', trigger: 'blur' }],
  gpuCount: [{ required: true, message: '请输入 GPU 数量', trigger: 'blur' }],
  totalMemoryGb: [{ required: true, message: '请输入总显存', trigger: 'blur' }],
}

// ==================== 计算属性 ====================
const filteredNodes = computed(() => {
  if (!filterText.value) return nodes.value
  const q = filterText.value.toLowerCase()
  return nodes.value.filter(n =>
    n.nodeName.toLowerCase().includes(q) || n.hostIp.includes(q)
  )
})

const healthStatusType = computed(() => {
  if (overview.totalNodes === 0) return 'info'
  if (overview.errorNodes > 0) return 'danger'
  if (overview.offlineNodes > 0) return 'warning'
  return 'success'
})

const healthStatusText = computed(() => {
  if (overview.totalNodes === 0) return '无节点'
  if (overview.errorNodes > 0) return '异常'
  if (overview.offlineNodes > 0) return '降级'
  return '健康'
})

// ==================== 方法 ====================
let refreshTimer: ReturnType<typeof setInterval> | null = null

/** 从 Axios 响应中提取 ApiResponse 数据 */
function extractData<T>(res: any): ApiResponse<T> {
  return res.data as ApiResponse<T>
}

async function refreshAll() {
  loading.value = true
  try {
    const [overviewRes, nodesRes] = await Promise.all([
      gpuApi.overview(),
      gpuApi.nodesWithMetrics(),
    ])

    const overviewData = extractData<GpuPoolOverview>(overviewRes)
    const nodesData = extractData<GpuNodeWithMetrics[]>(nodesRes)

    if (overviewData.code === 200) {
      Object.assign(overview, overviewData.data)
    }
    if (nodesData.code === 200) {
      nodes.value = nodesData.data || []
    }
  } catch (e) {
    console.error('刷新失败:', e)
  } finally {
    loading.value = false
  }
}

async function onExpand(row: GpuNodeWithMetrics, expandedRows: GpuNodeWithMetrics[]) {
  if (expandedRows.includes(row) && (!row.metrics || row.metrics.length === 0)) {
    try {
      const res = await gpuApi.getLatestMetrics(row.id)
      const data = extractData<any>(res)
      if (data.code === 200) {
        row.metrics = data.data || []
      }
    } catch (e) {
      console.error('加载指标失败:', e)
    }
  }
}

function showRegisterDialog() {
  isEditing.value = false
  editingId.value = null
  Object.assign(form, {
    nodeName: '',
    hostIp: '',
    gpuVendor: 'NVIDIA',
    gpuModel: '',
    gpuCount: 1,
    totalMemoryGb: 24,
    driverVersion: '',
    rackLocation: '',
  })
  dialogVisible.value = true
}

function editNode(node: GpuNode) {
  isEditing.value = true
  editingId.value = node.id
  Object.assign(form, {
    nodeName: node.nodeName,
    hostIp: node.hostIp,
    gpuVendor: node.gpuVendor,
    gpuModel: node.gpuModel,
    gpuCount: node.gpuCount,
    totalMemoryGb: node.totalMemoryGb,
    driverVersion: node.driverVersion || '',
    rackLocation: node.rackLocation || '',
  })
  dialogVisible.value = true
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEditing.value && editingId.value) {
      const res: any = await gpuApi.update(editingId.value, { ...form })
      if (res.data?.code === 200) {
        ElMessage.success('节点信息已更新')
      }
    } else {
      const res: any = await gpuApi.register({ ...form })
      if (res.data?.code === 200) {
        ElMessage.success('节点注册成功')
      }
    }
    dialogVisible.value = false
    await refreshAll()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

async function deleteNode(id: number) {
  try {
    const res: any = await gpuApi.delete(id)
    if (res.data?.code === 200) {
      ElMessage.success('节点已删除')
      await refreshAll()
    }
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '删除失败')
  }
}

// ==================== 工具函数 ====================
function vendorLabel(vendor: string): string {
  const map: Record<string, string> = {
    NVIDIA: 'NVIDIA', ASCEND: '昇腾', BIREN: '壁仞', CAMBRICON: '寒武纪',
  }
  return map[vendor] || vendor
}

function vendorTagType(vendor: string): string {
  const map: Record<string, string> = {
    NVIDIA: 'success', ASCEND: '', BIREN: 'warning', CAMBRICON: 'info',
  }
  return map[vendor] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = {
    ONLINE: '在线', OFFLINE: '离线', MAINTENANCE: '维护', ERROR: '故障',
  }
  return map[status] || status
}

function statusTagType(status: string): string {
  const map: Record<string, string> = {
    ONLINE: 'success', OFFLINE: 'info', MAINTENANCE: 'warning', ERROR: 'danger',
  }
  return map[status] || 'info'
}

function avgUtilization(node: GpuNodeWithMetrics): number {
  if (!node.metrics || node.metrics.length === 0) return 0
  const sum = node.metrics.reduce((s, m) => s + m.utilizationPct, 0)
  return Math.round(sum / node.metrics.length)
}

function utilizationTag(pct: number): string {
  if (pct > 90) return 'danger'
  if (pct > 70) return 'warning'
  return 'success'
}

function utilizationColor(pct: number): string {
  if (pct > 90) return '#F56C6C'
  if (pct > 70) return '#E6A23C'
  return '#67C23A'
}

function formatMb(mb: number): string {
  if (mb >= 1024) return (mb / 1024).toFixed(1) + ' GB'
  return Math.round(mb) + ' MB'
}

function formatTime(t: string | undefined): string {
  if (!t) return '-'
  const d = new Date(t)
  const now = new Date()
  const diff = Math.floor((now.getTime() - d.getTime()) / 1000)
  if (diff < 60) return '刚刚'
  if (diff < 3600) return `${Math.floor(diff / 60)} 分钟前`
  if (diff < 86400) return `${Math.floor(diff / 3600)} 小时前`
  return d.toLocaleDateString()
}

function isStale(node: GpuNodeWithMetrics): boolean {
  if (!node.lastHeartbeat) return true
  const diff = Date.now() - new Date(node.lastHeartbeat).getTime()
  return diff > 5 * 60 * 1000 // 5 分钟
}

function barWidth(count: number): string {
  const max = Math.max(...overview.byVendor.map(v => v.count), 1)
  return (count / max * 100) + '%'
}

function nodeRowClass({ row }: { row: GpuNodeWithMetrics }): string {
  if (row.status === 'ERROR') return 'row-error'
  if (row.status === 'OFFLINE') return 'row-offline'
  return ''
}

// ==================== 生命周期 ====================
onMounted(() => {
  refreshAll()
  refreshTimer = setInterval(() => {
    if (autoRefresh.value) refreshAll()
  }, 15000) // 15 秒自动刷新
})

onUnmounted(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.gpu-resource-pool {
  padding: 0;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-left h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

/* 概览卡片 */
.overview-cards {
  margin-bottom: 16px;
}

.stat-card {
  text-align: center;
  padding: 20px 16px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid #ebeef5;
  transition: box-shadow .2s;
}

.stat-card:hover {
  box-shadow: 0 4px 12px rgba(0,0,0,.08);
}

.stat-card .stat-value {
  font-size: 32px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-card .stat-label {
  font-size: 13px;
  color: #909399;
  margin-top: 6px;
}

.stat-card.total .stat-value { color: #409EFF; }
.stat-card.online .stat-value { color: #67C23A; }
.stat-card.offline .stat-value { color: #909399; }
.stat-card.error .stat-value { color: #F56C6C; }

/* 节点列表 */
.node-list-card {
  min-height: 400px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.node-name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.status-dot.online { background: #67C23A; }
.status-dot.offline { background: #909399; }
.status-dot.maintenance { background: #E6A23C; }
.status-dot.error { background: #F56C6C; }

.util-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.util-text {
  font-size: 13px;
  color: #606266;
}

.stale-heartbeat {
  color: #F56C6C;
}

.no-data {
  color: #C0C4CC;
}

/* 展开详情 */
.expand-detail {
  padding: 16px 24px;
  background: #fafafa;
}

.per-gpu-metrics {
  margin-top: 16px;
}

.per-gpu-metrics h4 {
  margin: 0 0 12px;
  font-size: 14px;
  color: #303133;
}

.gpu-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 12px;
}

.gpu-metric-card {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px 16px;
}

.gpu-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}

.gpu-index {
  font-weight: 600;
  font-size: 14px;
}

.gpu-card-body .metric-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
  font-size: 13px;
  color: #606266;
}

.gpu-card-body .metric-row:last-child {
  margin-bottom: 0;
}

.metric-value {
  font-weight: 500;
}

.temp-high {
  color: #F56C6C;
  font-weight: 600;
}

.no-metrics {
  margin-top: 16px;
}

/* 侧边面板 */
.side-card {
  margin-bottom: 16px;
}

.vendor-chart {
  padding: 4px 0;
}

.vendor-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.vendor-bar:last-child {
  margin-bottom: 0;
}

.bar-wrapper {
  flex: 1;
  height: 8px;
  background: #f0f0f0;
  border-radius: 4px;
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  background: #409EFF;
  border-radius: 4px;
  transition: width .3s;
  min-width: 4px;
}

.bar-count {
  font-weight: 600;
  font-size: 14px;
  min-width: 20px;
  text-align: right;
}

.no-vendor {
  padding: 16px 0;
}

.health-panel {
  font-size: 13px;
}

.health-item {
  margin-bottom: 12px;
  font-weight: 500;
  color: #303133;
}

/* 表格行样式 */
:deep(.row-error) {
  background-color: #fef0f0 !important;
}

:deep(.row-offline) {
  background-color: #f5f7fa !important;
}

/* 响应式 */
@media (max-width: 1400px) {
  .overview-cards .el-col {
    flex: 0 0 50%;
    max-width: 50%;
    margin-bottom: 12px;
  }
}
</style>
