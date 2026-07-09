<template>
  <div class="model-compare-panel">
    <!-- 共享输入区 -->
    <div class="mcp-input-area">
      <div class="mcp-input-row">
        <el-input
          v-model="question"
          type="textarea"
          :rows="2"
          placeholder="输入您的问题，将同时发送给所有模型..."
          @keydown.enter.ctrl="sendToAll"
        />
        <el-button
          type="primary"
          @click="sendToAll"
          :loading="isRunning"
          :disabled="!question.trim()"
          style="align-self: flex-end; margin-left: 12px;"
        >
          {{ isRunning ? '生成中...' : '发送' }}
        </el-button>
      </div>
      <div class="mcp-model-tags">
        <el-tag
          v-for="m in models"
          :key="m.id"
          :type="m.running ? 'primary' : 'info'"
          size="small"
          effect="plain"
          class="mcp-model-tag"
        >
          {{ m.label }}
        </el-tag>
      </div>
    </div>

    <!-- 多列对比区 -->
    <div class="mcp-columns" :class="{ 'mcp-2col': models.length === 2, 'mcp-3col': models.length >= 3 }">
      <div
        v-for="(model, idx) in models"
        :key="model.id"
        class="mcp-column"
        :class="{
          'mcp-pending': model.status === 'pending',
          'mcp-streaming': model.status === 'streaming',
          'mcp-done': model.status === 'done',
          'mcp-error': model.status === 'error',
        }"
      >
        <!-- 模型标题 -->
        <div class="mcp-col-header">
          <div class="mcp-col-header-left">
            <span class="mcp-col-dot" :class="model.status"></span>
            <span class="mcp-col-name">{{ model.label }}</span>
          </div>
          <div class="mcp-col-header-right">
            <span v-if="model.status === 'streaming'" class="mcp-col-speed">{{ model.speed || 0 }} tok/s</span>
            <el-tag v-if="model.status === 'done'" type="success" size="small">完成</el-tag>
            <el-tag v-if="model.status === 'error'" type="danger" size="small">错误</el-tag>
          </div>
        </div>

        <!-- 对话内容区 -->
        <div class="mcp-col-body" :ref="el => setColRef(model.id, el as HTMLDivElement)">
          <!-- 空状态 -->
          <div v-if="model.status === 'idle'" class="mcp-empty">
            <span>等待输入...</span>
          </div>

          <!-- 加载中 -->
          <div v-if="model.status === 'pending'" class="mcp-empty">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>排队中...</span>
          </div>

          <!-- 流式输出 -->
          <div v-if="model.status === 'streaming' || model.status === 'done'" class="mcp-messages">
            <div class="mcp-msg user">
              <div class="mcp-msg-bubble">{{ question }}</div>
            </div>
            <div class="mcp-msg assistant">
              <div class="mcp-msg-bubble" v-html="renderMarkdown(model.content)"></div>
              <span v-if="model.status === 'streaming'" class="mcp-cursor">|</span>
            </div>
          </div>

          <!-- 错误 -->
          <div v-if="model.status === 'error'" class="mcp-error-block">
            <p>{{ model.errorMsg || '请求失败' }}</p>
            <el-button size="small" @click="retryModel(model.id)">重试</el-button>
          </div>
        </div>

        <!-- 评分区 -->
        <div v-if="model.status === 'done'" class="mcp-col-footer">
          <div class="mcp-rating">
            <span class="mcp-rate-label">评分</span>
            <el-rate
              v-model="model.rating"
              :max="5"
              size="small"
              @change="(v: number) => emit('rate', model.id, v)"
            />
          </div>
          <el-input
            v-model="model.note"
            size="small"
            placeholder="备注..."
            class="mcp-note"
          />
        </div>
      </div>
    </div>

    <!-- 底部操作 -->
    <div v-if="hasResults" class="mcp-footer">
      <el-button @click="clearAll">清空</el-button>
      <el-button type="primary" @click="exportCompare">导出对比报告</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, nextTick } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { marked } from 'marked'

// ============ Types ============
export interface CompareModel {
  id: string
  label: string
  endpoint?: string
  status: 'idle' | 'pending' | 'streaming' | 'done' | 'error'
  running: boolean
  content: string
  errorMsg?: string
  speed: number
  rating: number
  note: string
}

// ============ Props ============
const props = withDefaults(defineProps<{
  models?: CompareModel[]
}>(), {
  models: () => [],
})

// ============ Emits ============
const emit = defineEmits<{
  send: [question: string, modelIds: string[]]
  rate: [modelId: string, rating: number]
}>()

// ============ State ============
const question = ref('')
const isRunning = ref(false)
const colRefs: Record<string, HTMLDivElement | null> = {}

const defaultModels: CompareModel[] = (props.models || [
  { id: 'deepseek-v2', label: 'DeepSeek V2' },
  { id: 'qwen-7b', label: 'Qwen 7B' },
  { id: 'chatglm3-6b', label: 'ChatGLM3 6B' },
]).map(m => ({
  id: m.id,
  label: m.label,
  status: 'idle' as const,
  running: false,
  content: '',
  speed: 0,
  rating: 0,
  note: '',
}))

const models = reactive<CompareModel[]>(defaultModels)

function setColRef(id: string, el: HTMLDivElement | null) {
  colRefs[id] = el
}

// ============ Computed ============
const hasResults = computed(() => models.some(m => m.status === 'done'))

// ============ Methods ============
async function sendToAll() {
  if (!question.value.trim() || isRunning.value) return

  const q = question.value.trim()
  isRunning.value = true

  // 重置所有模型状态
  models.forEach(m => {
    m.status = 'pending'
    m.running = true
    m.content = ''
    m.speed = 0
  })

  // 并行发起请求
  const modelIds = models.map(m => m.id)
  emit('send', q, modelIds)

  // SSE 流式接收
  const promises = models.map(async (model) => {
    try {
      model.status = 'streaming'
      const startTime = Date.now()
      let charCount = 0

      const resp = await fetch('/api/ai/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          model: model.id,
          messages: [{ role: 'user', content: q }],
          stream: true,
        }),
      })

      if (!resp.ok) {
        throw new Error(`HTTP ${resp.status}`)
      }

      const reader = resp.body?.getReader()
      const decoder = new TextDecoder()

      if (reader) {
        while (true) {
          const { done, value } = await reader.read()
          if (done) break

          const text = decoder.decode(value, { stream: true })
          const lines = text.split('\n')

          for (const line of lines) {
            if (line.startsWith('data: ')) {
              const data = line.slice(6).trim()
              if (data === '[DONE]') {
                model.status = 'done'
                model.running = false
                continue
              }
              try {
                const json = JSON.parse(data)
                const chunk = json.choices?.[0]?.delta?.content || ''
                model.content += chunk
                charCount += chunk.length

                // 计算速度
                const elapsed = (Date.now() - startTime) / 1000
                model.speed = elapsed > 0 ? Math.round(charCount / elapsed) : 0

                // 自动滚动
                nextTick(() => {
                  const el = colRefs[model.id]
                  if (el) el.scrollTop = el.scrollHeight
                })
              } catch { /* ignore */ }
            }
          }
        }
      }

      model.status = 'done'
      model.running = false
    } catch (e: any) {
      model.status = 'error'
      model.running = false
      model.errorMsg = e.message
    }
  })

  await Promise.allSettled(promises)
  isRunning.value = false
}

function retryModel(modelId: string) {
  const model = models.find(m => m.id === modelId)
  if (!model) return
  model.status = 'pending'
  model.content = ''
  model.errorMsg = ''
  // 单模型重试
  sendToAll()
}

function clearAll() {
  question.value = ''
  models.forEach(m => {
    m.status = 'idle'
    m.running = false
    m.content = ''
    m.errorMsg = ''
    m.speed = 0
    m.rating = 0
    m.note = ''
  })
}

function renderMarkdown(text: string) {
  if (!text) return ''
  return marked.parse(text) as string
}

function exportCompare() {
  const lines: string[] = ['# 多模型对比报告', '', `## 问题`, '', question.value, '', '## 模型回答', '']

  for (const m of models) {
    if (m.status !== 'done') continue
    lines.push(`### ${m.label}`, '')
    lines.push(m.content, '')
    lines.push(`评分: ${'★'.repeat(m.rating)}${'☆'.repeat(5 - m.rating)}`, '')
    if (m.note) lines.push(`备注: ${m.note}`, '')
    lines.push('---', '')
  }

  // 下载为 Markdown 文件
  const blob = new Blob([lines.join('\n')], { type: 'text/markdown' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `模型对比报告_${new Date().toISOString().slice(0, 10)}.md`
  a.click()
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
.model-compare-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

/* 输入区 */
.mcp-input-area {
  padding: 12px 16px;
  border-bottom: 1px solid #ebeef5;
}

.mcp-input-row {
  display: flex;
  align-items: flex-end;
}

.mcp-model-tags {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}

.mcp-model-tag {
  font-size: 11px;
}

/* 多列 */
.mcp-columns {
  flex: 1;
  display: grid;
  gap: 1px;
  background: #ebeef5;
  overflow: hidden;
}

.mcp-3col { grid-template-columns: 1fr 1fr 1fr; }
.mcp-2col { grid-template-columns: 1fr 1fr; }

.mcp-column {
  display: flex;
  flex-direction: column;
  background: #fff;
  min-height: 0;
}

/* 列头 */
.mcp-col-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-bottom: 1px solid #f2f3f5;
  background: #fafafa;
  flex-shrink: 0;
}

.mcp-col-header-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mcp-col-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #c0c4cc;
}

.mcp-col-dot.streaming { background: #409eff; animation: pulse 1s infinite; }
.mcp-col-dot.done { background: #67c23a; }
.mcp-col-dot.error { background: #f56c6c; }

.mcp-col-name {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}

.mcp-col-speed {
  font-size: 11px;
  color: #909399;
}

/* 列体 */
.mcp-col-body {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
}

.mcp-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 0;
  gap: 8px;
  color: #c0c4cc;
  font-size: 13px;
}

/* 消息 */
.mcp-msg {
  margin-bottom: 8px;
}

.mcp-msg.user { text-align: right; }

.mcp-msg-bubble {
  display: inline-block;
  max-width: 85%;
  padding: 6px 10px;
  border-radius: 6px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}

.mcp-msg.user .mcp-msg-bubble {
  background: #ecf5ff;
  color: #409eff;
}

.mcp-msg.assistant .mcp-msg-bubble {
  background: #f5f7fa;
  color: #303133;
}

.mcp-cursor {
  display: inline-block;
  color: #409eff;
  animation: blink 1s infinite;
  font-weight: bold;
}

@keyframes blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.4; }
}

/* 错误 */
.mcp-error-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px;
  color: #f56c6c;
  font-size: 13px;
}

/* 列底 */
.mcp-col-footer {
  padding: 8px 12px;
  border-top: 1px solid #f2f3f5;
  background: #fafafa;
}

.mcp-rating {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}

.mcp-rate-label {
  font-size: 12px;
  color: #909399;
}

.mcp-note {
  font-size: 12px;
}

/* 底部 */
.mcp-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 10px 16px;
  border-top: 1px solid #ebeef5;
}

/* 内部 markdown 样式 */
.mcp-msg-bubble :deep(p) { margin: 0.3em 0; }
.mcp-msg-bubble :deep(pre) { background: #2d3748; color: #e2e8f0; padding: 8px; border-radius: 4px; overflow-x: auto; font-size: 12px; }
.mcp-msg-bubble :deep(code) { background: rgba(0,0,0,0.06); padding: 1px 4px; border-radius: 3px; font-size: 0.9em; }
.mcp-msg-bubble :deep(ul), .mcp-msg-bubble :deep(ol) { padding-left: 1.2em; }
.mcp-msg-bubble :deep(blockquote) { border-left: 3px solid #409eff; margin: 4px 0; padding-left: 8px; color: #909399; }
</style>
