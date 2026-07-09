<template>
  <div class="system-config">
    <el-tabs v-model="activeTab">
      <!-- 基本设置 -->
      <el-tab-pane label="基本设置" name="basic">
        <el-card>
          <el-form label-width="120px" label-position="left">
            <el-form-item label="平台名称">
              <el-input v-model="config.platformName" placeholder="AI 通识实训平台" />
            </el-form-item>
            <el-form-item label="学期设置">
              <el-select v-model="config.currentSemester" placeholder="当前学期" style="width:200px">
                <el-option label="2025-2026 第一学期" value="2025-1" />
                <el-option label="2025-2026 第二学期" value="2025-2" />
                <el-option label="2026-2027 第一学期" value="2026-1" />
              </el-select>
            </el-form-item>
            <el-form-item label="JWT 过期时间">
              <el-input-number v-model="config.jwtExpirationMinutes" :min="5" :max="1440" /> 分钟
            </el-form-item>
            <el-form-item label="Refresh Token">
              <el-input-number v-model="config.refreshTokenDays" :min="1" :max="90" /> 天
            </el-form-item>
            <el-form-item label="允许注册">
              <el-switch v-model="config.allowRegistration" />
            </el-form-item>
            <el-form-item label="注册审核">
              <el-switch v-model="config.requireApproval" />
            </el-form-item>
            <el-form-item label="邀请码">
              <el-input v-model="config.inviteCode" placeholder="留空则不启用邀请码" style="width:200px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveBasicConfig">保存设置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- GPU 阈值 -->
      <el-tab-pane label="GPU 监控" name="gpu">
        <el-card>
          <el-form label-width="140px" label-position="left">
            <el-form-item label="心跳超时(分钟)">
              <el-input-number v-model="config.gpuHeartbeatTimeoutMin" :min="1" :max="60" />
              <span class="hint">节点超时未上报心跳即标记为 OFFLINE</span>
            </el-form-item>
            <el-form-item label="GPU 利用率告警(%)">
              <el-input-number v-model="config.gpuUtilizationWarnPct" :min="0" :max="100" />
              <span class="hint">低于此值触发告警</span>
            </el-form-item>
            <el-form-item label="GPU 温度告警(°C)">
              <el-input-number v-model="config.gpuTemperatureWarnC" :min="30" :max="120" />
              <span class="hint">高于此值触发告警</span>
            </el-form-item>
            <el-form-item label="GPU 内存告警(%)">
              <el-input-number v-model="config.gpuMemoryWarnPct" :min="0" :max="100" />
              <span class="hint">使用率高于此值触发告警</span>
            </el-form-item>
            <el-form-item label="指标保留天数">
              <el-input-number v-model="config.metricsRetentionDays" :min="1" :max="365" />
              <span class="hint">历史监控数据保留天数</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveGpuConfig">保存设置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- AI 服务 -->
      <el-tab-pane label="AI 服务" name="ai">
        <el-card>
          <el-form label-width="140px" label-position="left">
            <el-form-item label="vLLM 地址">
              <el-input v-model="config.vllmBaseUrl" placeholder="http://localhost:8000/v1" />
            </el-form-item>
            <el-form-item label="默认模型">
              <el-input v-model="config.defaultModel" placeholder="Qwen2.5-7B-Instruct" />
            </el-form-item>
            <el-form-item label="最大 Token">
              <el-input-number v-model="config.maxTokens" :min="256" :max="32768" :step="256" />
            </el-form-item>
            <el-form-item label="温度">
              <el-slider v-model="config.temperature" :min="0" :max="2" :step="0.1" style="width:200px" />
              <span style="margin-left:12px">{{ config.temperature }}</span>
            </el-form-item>
            <el-form-item label="RAG 检索数">
              <el-input-number v-model="config.ragTopK" :min="1" :max="20" />
              <span class="hint">知识库检索返回条数</span>
            </el-form-item>
            <el-form-item label="对话历史轮数">
              <el-input-number v-model="config.chatHistoryRounds" :min="0" :max="20" />
              <span class="hint">每次请求携带的历史对话轮数</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveAiConfig">保存设置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- 归档策略 -->
      <el-tab-pane label="归档策略" name="archive">
        <el-card>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
            <span>归档策略管理</span>
            <el-button type="primary" size="small" @click="showPolicyDialog = true">新增策略</el-button>
          </div>
          <el-table :data="policies" v-loading="policyLoading" stripe>
            <el-table-column prop="policyName" label="名称" width="180" />
            <el-table-column prop="triggerEvent" label="触发方式" width="120">
              <template #default="{ row }">
                <el-tag size="small">{{ triggerLabel(row.triggerEvent) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="cronExpression" label="Cron" width="150" />
            <el-table-column prop="retentionDays" label="保留天数" width="100" />
            <el-table-column prop="isActive" label="状态" width="80">
              <template #default="{ row }">
                <el-switch :model-value="row.isActive" @change="togglePolicy(row)" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button text type="primary" size="small" @click="editPolicy(row)">编辑</el-button>
                <el-button text type="danger" size="small" @click="deletePolicy(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 策略编辑对话框 -->
    <el-dialog v-model="showPolicyDialog" :title="editingPolicy ? '编辑策略' : '新增策略'" width="480px" @closed="resetPolicyForm">
      <el-form :model="policyForm" label-width="100px">
        <el-form-item label="名称">
          <el-input v-model="policyForm.policyName" />
        </el-form-item>
        <el-form-item label="触发方式">
          <el-select v-model="policyForm.triggerEvent">
            <el-option label="学期结束" value="SEMESTER_END" />
            <el-option label="手动触发" value="MANUAL" />
            <el-option label="定时调度" value="SCHEDULED" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="policyForm.triggerEvent === 'SCHEDULED'" label="Cron 表达式">
          <el-input v-model="policyForm.cronExpression" placeholder="0 0 2 * * ?" />
        </el-form-item>
        <el-form-item label="保留天数">
          <el-input-number v-model="policyForm.retentionDays" :min="30" :max="3650" />
        </el-form-item>
        <el-form-item label="存储路径">
          <el-input v-model="policyForm.storageLocation" placeholder="/data/archives/" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="policyForm.isActive" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showPolicyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitPolicy">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/endpoints'

const activeTab = ref('basic')

const config = reactive({
  platformName: 'AI 通识实训平台',
  currentSemester: '2026-1',
  jwtExpirationMinutes: 30,
  refreshTokenDays: 7,
  allowRegistration: true,
  requireApproval: false,
  inviteCode: '',
  gpuHeartbeatTimeoutMin: 5,
  gpuUtilizationWarnPct: 10,
  gpuTemperatureWarnC: 85,
  gpuMemoryWarnPct: 90,
  metricsRetentionDays: 30,
  vllmBaseUrl: 'http://localhost:8000/v1',
  defaultModel: 'Qwen2.5-7B-Instruct',
  maxTokens: 4096,
  temperature: 0.7,
  ragTopK: 5,
  chatHistoryRounds: 10,
})

function triggerLabel(t: string) {
  const m: Record<string, string> = { SEMESTER_END: '学期结束', MANUAL: '手动', SCHEDULED: '定时' }
  return m[t] || t
}

function saveBasicConfig() { ElMessage.success('基本设置已保存（前端演示）') }
function saveGpuConfig() { ElMessage.success('GPU 监控设置已保存（前端演示）') }
function saveAiConfig() { ElMessage.success('AI 服务设置已保存（前端演示）') }

// --- 归档策略 ---
const policies = ref<any[]>([])
const policyLoading = ref(false)
const showPolicyDialog = ref(false)
const editingPolicy = ref<any>(null)
const policyForm = reactive({ policyName: '', triggerEvent: 'SEMESTER_END', cronExpression: '', retentionDays: 365, storageLocation: '', isActive: true })

async function loadPolicies() {
  policyLoading.value = true
  try {
    const res = await adminApi.listArchivePolicies()
    const d = res.data as any
    policies.value = d.data || d || []
  } finally {
    policyLoading.value = false
  }
}

function editPolicy(p: any) {
  editingPolicy.value = p
  Object.assign(policyForm, { ...p })
  showPolicyDialog.value = true
}

function resetPolicyForm() {
  editingPolicy.value = null
  Object.assign(policyForm, { policyName: '', triggerEvent: 'SEMESTER_END', cronExpression: '', retentionDays: 365, storageLocation: '', isActive: true })
}

async function submitPolicy() {
  try {
    if (editingPolicy.value) {
      await adminApi.updateArchivePolicy(editingPolicy.value.id, { ...policyForm })
      ElMessage.success('策略已更新')
    } else {
      await adminApi.createArchivePolicy({ ...policyForm })
      ElMessage.success('策略已创建')
    }
    showPolicyDialog.value = false
    loadPolicies()
  } catch (e) {
    ElMessage.error('操作失败')
  }
}

async function togglePolicy(p: any) {
  await adminApi.toggleArchivePolicy(p.id)
  ElMessage.success(`策略已${p.isActive ? '停用' : '启用'}`)
  loadPolicies()
}

async function deletePolicy(id: number) {
  await ElMessageBox.confirm('确定删除此策略？', '提示', { type: 'warning' })
  await adminApi.deleteArchivePolicy(id)
  ElMessage.success('策略已删除')
  loadPolicies()
}

onMounted(() => loadPolicies())
</script>

<style scoped>
.system-config { padding: 20px; }
.hint { font-size: 12px; color: #909399; margin-left: 8px; }
</style>
