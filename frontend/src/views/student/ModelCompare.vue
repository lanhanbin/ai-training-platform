<template>
  <div class="model-compare-page">
    <header class="compare-header">
      <h2>⚖️ 多模型对比</h2>
      <span class="subtitle">同一问题同时向多个模型提问，对比回答差异</span>
    </header>

    <!-- 模型选择 -->
    <div class="model-select-bar">
      <span class="select-label">选择模型 (2~3个)：</span>
      <el-select
        v-model="selectedModels"
        placeholder="选择模型"
        style="width: 400px"
        multiple
        filterable
        :max-collapse-tags="3"
        :max="3"
      >
        <el-option
          v-for="m in onlineModels"
          :key="m.modelName"
          :label="`${m.displayName || m.modelName} (${m.vendor})`"
          :value="m.modelName"
        />
      </el-select>
      <el-button type="primary" :icon="Promotion" :disabled="!canSend" :loading="comparing" @click="startCompare">
        开始对比
      </el-button>
      <el-button v-if="hasResults" @click="clearResults">清空结果</el-button>
    </div>

    <!-- 问题输入 -->
    <div class="question-input">
      <el-input
        v-model="question"
        type="textarea"
        :rows="3"
        placeholder="输入你的问题，同时发给多个模型..."
        :disabled="comparing"
        @keydown.ctrl.enter="startCompare"
      />
    </div>

    <!-- 三栏结果 -->
    <div class="compare-columns">
      <div
        v-for="col in columns"
        :key="col.model"
        class="compare-col"
      >
        <div class="col-header">
          <span class="col-model-name">{{ col.displayName }}</span>
          <el-tag size="small" type="info">{{ col.vendor }}</el-tag>
          <span v-if="col.latency" class="col-latency">{{ col.latency }}ms</span>
        </div>
        <div class="col-body" ref="colBodies">
          <div v-if="!col.content && !col.streaming" class="col-empty">
            等待输入问题...
          </div>
          <div class="col-content" v-html="renderMarkdown(col.content)" />
          <div v-if="col.streaming" class="typing-indicator">
            <span class="dot"></span><span class="dot"></span><span class="dot"></span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Promotion } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { aiApi, type AiModel } from '@/api/endpoints'
import { marked } from 'marked'

interface CompareColumn {
  model: string
  displayName: string
  vendor: string
  content: string
  latency: number | null
  streaming: boolean
}

const question = ref('')
const selectedModels = ref<string[]>([])
const comparing = ref(false)
const columns = ref<CompareColumn[]>([])
const models = ref<AiModel[]>([])

const onlineModels = computed(() => models.value.filter((m) => m.status === 'ONLINE'))
const canSend = computed(() => !comparing.value && !!question.value.trim() && selectedModels.value.length >= 2)
const hasResults = computed(() => columns.value.some((c) => c.content))

onMounted(async () => {
  try {
    const res = await aiApi.listModels()
    models.value = res.data || []
    if (onlineModels.value.length >= 3) {
      selectedModels.value = onlineModels.value.slice(0, 3).map((m) => m.modelName)
    } else if (onlineModels.value.length >= 2) {
      selectedModels.value = onlineModels.value.slice(0, 2).map((m) => m.modelName)
    }
  } catch { /* ignore */ }
})

function renderMarkdown(text: string): string {
  if (!text) return ''
  try { return marked.parse(text) as string } catch { return text.replace(/\n/g, '<br>') }
}

function getModelInfo(name: string): { display: string; vendor: string } {
  const m = models.value.find((x) => x.modelName === name)
  return { display: m?.displayName || name, vendor: m?.vendor || '未知' }
}

function clearResults() {
  columns.value = []
  question.value = ''
}

async function startCompare() {
  if (!canSend.value) return

  const content = question.value.trim()
  // 构建列
  columns.value = selectedModels.value.map((name) => {
    const info = getModelInfo(name)
    return { model: name, displayName: info.display, vendor: info.vendor, content: '', latency: null, streaming: true }
  })
  comparing.value = true

  try {
    const response = await fetch(
      `${import.meta.env.VITE_API_BASE_URL || ''}/api/ai/chat/parallel`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${localStorage.getItem('access_token')}`,
        },
        body: JSON.stringify({
          models: selectedModels.value,
          messages: [{ role: 'user', content }],
        }),
      }
    )

    if (!response.ok) throw new Error(`HTTP ${response.status}`)

    const reader = response.body?.getReader()
    if (!reader) throw new Error('不支持流式响应')

    const decoder = new TextDecoder()
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        if (!line.startsWith('data: ')) continue
        const data = line.slice(6).trim()
        if (data === '[DONE]') continue

        try {
          const parsed = JSON.parse(data)
          if (parsed.done) {
            // 该模型完成
            const col = columns.value.find((c) => c.model === parsed.model)
            if (col) col.streaming = false
            continue
          }
          if (parsed.error) continue

          const delta = parsed.choices?.[0]?.delta?.content || ''
          const modelName = parsed._model
          if (modelName) {
            const col = columns.value.find((c) => c.model === modelName)
            if (col) col.content += delta
          }
        } catch { /* ignore */ }
      }
    }
  } catch (err: any) {
    ElMessage.error('对比请求失败: ' + (err.message || '未知错误'))
  } finally {
    comparing.value = false
    columns.value.forEach((c) => { c.streaming = false })
  }
}
</script>

<style scoped>
.model-compare-page {
  height: calc(100vh - var(--topbar-height) - 48px);
  display: flex; flex-direction: column;
  gap: 16px;
}

.compare-header {
  text-align: center; padding: 16px 0 0;
}
.compare-header h2 { margin: 0 0 4px; font-size: 22px; }
.subtitle { font-size: 13px; color: var(--text-secondary); }

.model-select-bar {
  display: flex; align-items: center; gap: 10px;
  padding: 0 20px; flex-wrap: wrap;
}
.select-label { font-size: 13px; color: var(--text-secondary); white-space: nowrap; }

.question-input {
  padding: 0 20px;
}

/* 三栏布局 */
.compare-columns {
  flex: 1; display: grid;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 12px; padding: 0 20px 20px; overflow: hidden;
}

.compare-col {
  background: var(--bg-card); border-radius: var(--radius-md);
  border: 1px solid var(--border-color); display: flex; flex-direction: column;
  overflow: hidden;
}

.col-header {
  padding: 12px 16px; border-bottom: 1px solid var(--border-color);
  display: flex; align-items: center; gap: 8px;
  background: linear-gradient(135deg, #f5f6fa, #eef0f5);
}
.col-model-name { font-weight: 600; font-size: 14px; }
.col-latency { font-size: 11px; color: var(--text-secondary); margin-left: auto; }

.col-body {
  flex: 1; overflow-y: auto; padding: 16px;
}
.col-empty { color: var(--text-secondary); text-align: center; padding-top: 40px; font-size: 13px; }
.col-content { font-size: 14px; line-height: 1.7; }

.col-content :deep(p) { margin: 0 0 8px; }
.col-content :deep(p:last-child) { margin-bottom: 0; }
.col-content :deep(pre) {
  background: #282c34; color: #abb2bf; padding: 10px 12px; border-radius: 6px;
  overflow-x: auto; font-size: 12px;
}
.col-content :deep(code) { font-family: 'Fira Code', monospace; font-size: 12px; }

.typing-indicator { display: flex; gap: 4px; padding: 8px 0; }
.typing-indicator .dot {
  width: 6px; height: 6px; border-radius: 50%; background: var(--text-secondary);
  animation: blink 1.4s infinite;
}
.typing-indicator .dot:nth-child(2) { animation-delay: 0.2s; }
.typing-indicator .dot:nth-child(3) { animation-delay: 0.4s; }
@keyframes blink { 0%,60%,100% { opacity: 0.2; } 30% { opacity: 1; } }
</style>
