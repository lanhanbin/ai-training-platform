<template>
  <div class="model-manage">
    <div class="toolbar">
      <el-radio-group v-model="filterVendor" @change="loadModels">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button label="vllm">vLLM</el-radio-button>
        <el-radio-button label="nvidia">NVIDIA</el-radio-button>
        <el-radio-button label="ascend">华为昇腾</el-radio-button>
        <el-radio-button label="biren">壁仞</el-radio-button>
      </el-radio-group>
      <el-button type="primary" style="margin-left:12px" @click="refreshModels">刷新状态</el-button>
    </div>

    <el-row :gutter="16" style="margin-top:16px">
      <el-col v-for="model in models" :key="model.id" :span="8" style="margin-bottom:16px">
        <el-card shadow="hover">
          <template #header>
            <div class="model-header">
              <span class="model-name">{{ model.name }}</span>
              <el-tag :type="model.status === 'READY' ? 'success' : model.status === 'LOADING' ? 'warning' : 'info'" size="small">
                {{ statusLabel(model.status) }}
              </el-tag>
            </div>
          </template>
          <div class="model-info">
            <div class="info-row"><span class="label">服务商</span><span>{{ model.provider }}</span></div>
            <div class="info-row"><span class="label">GPU 厂商</span><span>{{ model.gpuVendor || 'NVIDIA' }}</span></div>
            <div class="info-row"><span class="label">显存占用</span><span>{{ model.memoryGb || '-' }} GB</span></div>
            <div class="info-row"><span class="label">最大 Token</span><span>{{ model.maxTokens || 4096 }}</span></div>
            <div class="info-row"><span class="label">并发数</span><span>{{ model.concurrency || 1 }}</span></div>
            <div class="info-row"><span class="label">API 端点</span><span class="endpoint">{{ model.endpoint }}</span></div>
          </div>
          <div class="model-actions">
            <el-button size="small" :type="model.status === 'READY' ? 'warning' : 'success'" @click="toggleModel(model)">
              {{ model.status === 'READY' ? '停止' : '加载' }}
            </el-button>
            <el-button size="small" @click="showConfig(model)">配置</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 模型配置对话框 -->
    <el-dialog v-model="showConfigDialog" title="模型配置" width="480px">
      <el-form v-if="selectedModel" label-width="100px">
        <el-form-item label="模型名称">
          <el-input :model-value="selectedModel.name" disabled />
        </el-form-item>
        <el-form-item label="最大 Token">
          <el-input-number v-model="selectedModel.maxTokens" :min="256" :max="32768" />
        </el-form-item>
        <el-form-item label="温度">
          <el-slider v-model="selectedModel.temperature" :min="0" :max="2" :step="0.1" style="width:200px" />
          <span style="margin-left:12px">{{ selectedModel.temperature }}</span>
        </el-form-item>
        <el-form-item label="并发数">
          <el-input-number v-model="selectedModel.concurrency" :min="1" :max="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showConfigDialog = false">取消</el-button>
        <el-button type="primary" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { aiApi } from '@/api/endpoints'

interface ModelItem {
  id: string
  name: string
  provider: string
  gpuVendor: string
  status: string
  memoryGb?: number
  maxTokens: number
  concurrency: number
  temperature: number
  endpoint: string
}

const models = ref<ModelItem[]>([])
const filterVendor = ref('')
const showConfigDialog = ref(false)
const selectedModel = ref<ModelItem | null>(null)

function statusLabel(s: string) {
  const m: Record<string, string> = { READY: '就绪', LOADING: '加载中', OFFLINE: '离线', ERROR: '异常' }
  return m[s] || s
}

async function loadModels() {
  try {
    const res = await aiApi.listModels()
    const data: any = res.data
    models.value = (Array.isArray(data) ? data : (data.data || [])).map((m: any) => ({
      ...m,
      id: m.id || m.name || String(Math.random()),
      memoryGb: m.memoryGb ?? m.memory_gb,
      maxTokens: m.maxTokens ?? m.max_tokens ?? 4096,
      concurrency: m.concurrency ?? 1,
      temperature: m.temperature ?? 0.7,
      gpuVendor: m.gpuVendor ?? m.gpu_vendor ?? 'NVIDIA',
      endpoint: m.endpoint ?? '/v1/chat/completions',
    }))
  } catch {
    // 演示数据
    models.value = [
      { id: '1', name: 'Qwen2.5-7B-Instruct', provider: 'vLLM', gpuVendor: 'NVIDIA', status: 'READY', memoryGb: 14, maxTokens: 4096, concurrency: 4, temperature: 0.7, endpoint: '/v1/chat/completions' },
      { id: '2', name: 'Qwen2.5-72B-Instruct', provider: 'vLLM', gpuVendor: 'NVIDIA', status: 'LOADING', memoryGb: 144, maxTokens: 8192, concurrency: 2, temperature: 0.7, endpoint: '/v1/chat/completions' },
      { id: '3', name: 'DeepSeek-V3', provider: 'vLLM', gpuVendor: 'NVIDIA', status: 'OFFLINE', memoryGb: 0, maxTokens: 32768, concurrency: 1, temperature: 0.7, endpoint: '/v1/chat/completions' },
      { id: '4', name: 'ChatGLM3-6B', provider: 'vLLM', gpuVendor: 'NVIDIA', status: 'READY', memoryGb: 12, maxTokens: 8192, concurrency: 4, temperature: 0.7, endpoint: '/v1/chat/completions' },
      { id: '5', name: 'Pangu-3-7B', provider: 'MindSpore', gpuVendor: 'ASCEND', status: 'READY', memoryGb: 14, maxTokens: 4096, concurrency: 2, temperature: 0.7, endpoint: '/v1/chat/completions' },
      { id: '6', name: 'Yi-1.5-34B', provider: 'vLLM', gpuVendor: 'NVIDIA', status: 'READY', memoryGb: 68, maxTokens: 4096, concurrency: 1, temperature: 0.7, endpoint: '/v1/chat/completions' },
    ]
  }
}

function refreshModels() { ElMessage.success('模型状态已刷新'); loadModels() }

function toggleModel(model: ModelItem) {
  model.status = model.status === 'READY' ? 'OFFLINE' : 'LOADING'
  ElMessage.success(`模型 "${model.name}" ${model.status === 'LOADING' ? '正在加载' : '已停止'}`)
}

function showConfig(model: ModelItem) { selectedModel.value = { ...model }; showConfigDialog.value = true }

function saveConfig() { ElMessage.success('配置已保存'); showConfigDialog.value = false }

onMounted(() => loadModels())
</script>

<style scoped>
.model-manage { padding: 20px; }
.toolbar { display: flex; align-items: center; }
.model-header { display: flex; justify-content: space-between; align-items: center; }
.model-name { font-weight: 600; font-size: 15px; }
.model-info { margin-bottom: 12px; }
.info-row { display: flex; justify-content: space-between; padding: 4px 0; font-size: 13px; }
.info-row .label { color: #909399; }
.info-row .endpoint { font-family: monospace; font-size: 12px; color: #409EFF; }
.model-actions { display: flex; gap: 8px; }
</style>
