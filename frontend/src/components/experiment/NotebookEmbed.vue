<template>
  <div class="notebook-embed" :class="{ fullscreen: isFullscreen }">
    <!-- 顶部状态栏 -->
    <div class="nb-toolbar">
      <div class="nb-status">
        <span class="nb-dot" :class="connectionStatus"></span>
        <span class="nb-text">{{ statusText }}</span>
      </div>
      <div class="nb-actions">
        <el-button size="small" text @click="toggleAiPanel" :type="showAiPanel ? 'primary' : 'default'">
          🤖 AI助教
        </el-button>
        <el-button size="small" text @click="toggleFullscreen">
          {{ isFullscreen ? '退出全屏' : '全屏' }}
        </el-button>
        <el-button v-if="showRefresh" size="small" text @click="refreshNotebook">刷新</el-button>
      </div>
    </div>

    <!-- 主体区域 -->
    <div class="nb-body">
      <!-- Notebook iframe -->
      <div class="nb-iframe-wrapper">
        <!-- 加载 / 错误遮罩 -->
        <div v-if="iframeLoading" class="nb-overlay">
          <el-icon class="is-loading" :size="36"><Loading /></el-icon>
          <p>正在连接 Jupyter 环境...</p>
          <p class="nb-hint">首次启动可能需要 10-30 秒</p>
        </div>

        <div v-else-if="iframeError" class="nb-overlay">
          <el-result icon="error" title="连接失败" :sub-title="iframeError">
            <template #extra>
              <el-button type="primary" size="small" @click="refreshNotebook">重试</el-button>
            </template>
          </el-result>
        </div>

        <iframe
          v-show="!iframeLoading && !iframeError"
          ref="iframeRef"
          :src="notebookUrl"
          class="nb-iframe"
          sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
          @load="onIframeLoad"
          @error="onIframeError"
        ></iframe>
      </div>

      <!-- AI 助教侧边栏 -->
      <transition name="slide-right">
        <div v-if="showAiPanel" class="nb-ai-panel">
          <div class="nb-ai-header">
            <span>AI 助教</span>
            <el-button size="small" text @click="showAiPanel = false">✕</el-button>
          </div>
          <div class="nb-ai-body">
            <!-- 快速问题 -->
            <div class="nb-quick-questions">
              <div
                v-for="(q, idx) in quickQuestions"
                :key="idx"
                class="nb-quick-q"
                @click="askQuestion(q)"
              >
                {{ q }}
              </div>
            </div>

            <!-- 消息列表 -->
            <div class="nb-messages" ref="msgListRef">
              <div
                v-for="(msg, idx) in messages"
                :key="idx"
                class="nb-msg"
                :class="msg.role"
              >
                <div class="nb-msg-content">{{ msg.content }}</div>
              </div>
              <div v-if="aiThinking" class="nb-msg assistant">
                <div class="nb-msg-content">
                  <span class="typing-dots"><span>.</span><span>.</span><span>.</span></span>
                </div>
              </div>
            </div>

            <!-- 输入框 -->
            <div class="nb-input-area">
              <el-input
                v-model="aiInput"
                placeholder="向AI助教提问..."
                @keyup.enter="askQuestion(aiInput)"
                size="small"
              >
                <template #append>
                  <el-button @click="askQuestion(aiInput)" :icon="'Promotion'" size="small" />
                </template>
              </el-input>
            </div>
          </div>
        </div>
      </transition>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'

// ============ Props ============
const props = withDefaults(defineProps<{
  notebookUrl?: string
  sessionId?: string
  autoConnect?: boolean
  showRefresh?: boolean
}>(), {
  autoConnect: true,
  showRefresh: true,
})

// ============ Emits ============
const emit = defineEmits<{
  ready: []
  error: [message: string]
}>()

// ============ State ============
const iframeRef = ref<HTMLIFrameElement>()
const msgListRef = ref<HTMLDivElement>()
const iframeLoading = ref(true)
const iframeError = ref('')
const connectionStatus = ref<'connecting' | 'connected' | 'error'>('connecting')
const isFullscreen = ref(false)
const showAiPanel = ref(false)
const aiInput = ref('')
const aiThinking = ref(false)

interface ChatMessage { role: 'user' | 'assistant'; content: string }

const messages = ref<ChatMessage[]>([])

// ============ Computed ============
const statusText = computed(() => {
  switch (connectionStatus.value) {
    case 'connecting': return '连接中...'
    case 'connected': return '已连接'
    case 'error': return '连接异常'
  }
})

const quickQuestions = [
  '这段代码有什么问题？',
  '如何理解这个语法？',
  '帮我解释一下这个错误',
  '给一个更简单的例子',
]

// ============ Methods ============
function onIframeLoad() {
  iframeLoading.value = false
  connectionStatus.value = 'connected'
  emit('ready')
}

function onIframeError() {
  iframeLoading.value = false
  connectionStatus.value = 'error'
  iframeError.value = '无法连接到 Jupyter 环境，请检查容器状态'
  emit('error', iframeError.value)
}

function refreshNotebook() {
  iframeLoading.value = true
  iframeError.value = ''
  connectionStatus.value = 'connecting'
  if (iframeRef.value) {
    iframeRef.value.src = iframeRef.value.src
  }
}

function toggleFullscreen() {
  isFullscreen.value = !isFullscreen.value
}

function toggleAiPanel() {
  showAiPanel.value = !showAiPanel.value
}

async function askQuestion(question: string) {
  if (!question.trim() || aiThinking.value) return

  messages.value.push({ role: 'user', content: question })
  aiInput.value = ''
  aiThinking.value = true
  scrollToBottom()

  try {
    // 通过 ai-svc 获取助教回答
    const resp = await fetch('/api/ai/assistant', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ query: question, session_id: props.sessionId }),
    })

    if (!resp.ok) throw new Error('请求失败')

    const reader = resp.body?.getReader()
    const decoder = new TextDecoder()
    let fullAnswer = ''

    messages.value.push({ role: 'assistant', content: '' })
    const answerIdx = messages.value.length - 1

    if (reader) {
      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        const text = decoder.decode(value, { stream: true })
        const lines = text.split('\n')
        for (const line of lines) {
          if (line.startsWith('data: ')) {
            const data = line.slice(6).trim()
            if (data === '[DONE]') continue
            try {
              const json = JSON.parse(data)
              const chunk = json.choices?.[0]?.delta?.content || json.answer || ''
              fullAnswer += chunk
              if (answerIdx >= 0) {
                messages.value[answerIdx].content = fullAnswer
              }
              scrollToBottom()
            } catch { /* ignore parse errors */ }
          }
        }
      }
    }
  } catch (e: any) {
    messages.value.push({ role: 'assistant', content: `抱歉，AI 助教暂时无法响应：${e.message}` })
  } finally {
    aiThinking.value = false
  }
}

function scrollToBottom() {
  setTimeout(() => {
    if (msgListRef.value) {
      msgListRef.value.scrollTop = msgListRef.value.scrollHeight
    }
  }, 50)
}

// ============ Lifecycle ============
onMounted(() => {
  if (iframeRef.value && props.notebookUrl) {
    // 监听全屏 ESC
    document.addEventListener('keydown', handleKeydown)
  }
})

onUnmounted(() => {
  document.removeEventListener('keydown', handleKeydown)
})

function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Escape' && isFullscreen.value) {
    isFullscreen.value = false
  }
}
</script>

<style scoped>
.notebook-embed {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  transition: all 0.3s;
}

.notebook-embed.fullscreen {
  position: fixed;
  top: 0;
  left: 0;
  width: 100vw;
  height: 100vh;
  z-index: 9999;
  border-radius: 0;
}

/* 顶部工具栏 */
.nb-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 12px;
  background: #f5f7fa;
  border-bottom: 1px solid #ebeef5;
  flex-shrink: 0;
}

.nb-status {
  display: flex;
  align-items: center;
  gap: 8px;
}

.nb-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.nb-dot.connecting {
  background: #e6a23c;
  animation: pulse 1s infinite;
}

.nb-dot.connected {
  background: #67c23a;
}

.nb-dot.error {
  background: #f56c6c;
}

.nb-text {
  font-size: 12px;
  color: #606266;
}

.nb-actions {
  display: flex;
  gap: 4px;
}

/* 主体 */
.nb-body {
  flex: 1;
  display: flex;
  overflow: hidden;
}

/* iframe */
.nb-iframe-wrapper {
  flex: 1;
  position: relative;
  background: #fafafa;
}

.nb-iframe {
  width: 100%;
  height: 100%;
  border: none;
}

.nb-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: #fff;
  z-index: 10;
}

.nb-overlay p {
  margin-top: 12px;
  color: #909399;
  font-size: 14px;
}

.nb-hint {
  font-size: 12px !important;
  color: #c0c4cc !important;
}

/* AI 面板 */
.nb-ai-panel {
  width: 320px;
  border-left: 1px solid #ebeef5;
  display: flex;
  flex-direction: column;
  background: #fafafa;
  flex-shrink: 0;
}

.nb-ai-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid #ebeef5;
  font-weight: 600;
  font-size: 14px;
}

.nb-ai-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.nb-quick-questions {
  padding: 8px;
}

.nb-quick-q {
  padding: 6px 10px;
  font-size: 12px;
  color: #409eff;
  cursor: pointer;
  border-radius: 4px;
  transition: background 0.2s;
}

.nb-quick-q:hover {
  background: #ecf5ff;
}

.nb-messages {
  flex: 1;
  overflow-y: auto;
  padding: 8px 12px;
}

.nb-msg {
  margin-bottom: 8px;
}

.nb-msg-content {
  display: inline-block;
  max-width: 90%;
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
}

.nb-msg.user .nb-msg-content {
  background: #409eff;
  color: #fff;
  float: right;
}

.nb-msg.assistant .nb-msg-content {
  background: #fff;
  border: 1px solid #e4e7ed;
  color: #303133;
}

.typing-dots span {
  animation: dot-pulse 1.2s infinite;
  font-size: 20px;
  line-height: 8px;
}

.typing-dots span:nth-child(1) { animation-delay: 0s; }
.typing-dots span:nth-child(2) { animation-delay: 0.2s; }
.typing-dots span:nth-child(3) { animation-delay: 0.4s; }

@keyframes dot-pulse {
  0%, 60%, 100% { opacity: 0.3; }
  30% { opacity: 1; }
}

.nb-input-area {
  padding: 8px 12px;
  border-top: 1px solid #ebeef5;
}

/* 过渡动画 */
.slide-right-enter-active,
.slide-right-leave-active {
  transition: all 0.3s ease;
}

.slide-right-enter-from,
.slide-right-leave-to {
  transform: translateX(100%);
  opacity: 0;
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}
</style>
