<template>
  <div class="ai-chat-page">
    <!-- 左侧：会话列表 -->
    <aside class="chat-sidebar">
      <div class="sidebar-header">
        <h3>对话历史</h3>
        <el-button type="primary" size="small" :icon="Plus" circle @click="createNewSession" />
      </div>
      <div class="session-list">
        <div
          v-for="s in sessions"
          :key="s.id"
          class="session-item"
          :class="{ active: s.id === currentSessionId }"
          @click="selectSession(s)"
        >
          <span class="session-icon">💬</span>
          <div class="session-info">
            <span class="session-title">{{ s.title }}</span>
            <span class="session-meta">{{ s.totalMessages }} 条 · {{ formatDate(s.updatedAt) }}</span>
          </div>
        </div>
        <div v-if="sessions.length === 0" class="no-sessions">
          <p>暂无对话记录</p>
        </div>
      </div>
    </aside>

    <!-- 主聊天区 -->
    <div class="chat-main">
      <header class="chat-header">
        <el-select
          v-model="selectedModel"
          placeholder="选择模型"
          style="width: 240px"
          size="small"
          filterable
        >
          <el-option
            v-for="m in onlineModels"
            :key="m.modelName"
            :label="`${m.displayName || m.modelName} (${m.modelSize || '?'})`"
            :value="m.modelName"
          >
            <span>{{ m.displayName || m.modelName }}</span>
            <el-tag size="small" style="margin-left:8px">{{ m.vendor }}</el-tag>
          </el-option>
        </el-select>
        <el-button size="small" @click="clearChat" :disabled="messages.length === 0">
          <el-icon><Delete /></el-icon> 清空
        </el-button>
      </header>

      <!-- 消息列表 -->
      <div class="chat-messages" ref="msgContainer">
        <div v-if="messages.length === 0" class="empty-chat">
          <div class="empty-icon">💬</div>
          <h3>AI 对话</h3>
          <p>选择一个模型，开始对话</p>
          <div class="quick-questions">
            <el-tag
              v-for="q in quickQuestions"
              :key="q"
              class="quick-tag"
              @click="sendMessage(q)"
            >{{ q }}</el-tag>
          </div>
        </div>

        <div
          v-for="(msg, idx) in messages"
          :key="idx"
          class="message-wrapper"
          :class="{ 'msg-user': msg.role === 'user', 'msg-assistant': msg.role === 'assistant' }"
        >
          <div class="message-avatar">{{ msg.role === 'user' ? '👤' : '🤖' }}</div>
          <div class="message-body">
            <div class="message-content" v-html="renderMarkdown(msg.content)" />
            <div v-if="msg.streaming" class="typing-indicator">
              <span class="dot"></span><span class="dot"></span><span class="dot"></span>
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="chat-input-area">
        <el-input
          v-model="inputText"
          type="textarea"
          :rows="2"
          placeholder="输入你的问题... (Shift+Enter 换行，Enter 发送)"
          :disabled="isStreaming"
          @keydown.enter.exact.prevent="sendMessage()"
        />
        <el-button
          type="primary"
          :icon="Promotion"
          :loading="isStreaming"
          :disabled="!canSend"
          @click="sendMessage()"
        >发送</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, nextTick, onMounted } from 'vue'
import { Plus, Delete, Promotion } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { aiApi, type ChatSession, type AiModel } from '@/api/endpoints'
import { marked } from 'marked'

// ===== 状态 =====
const selectedModel = ref('')
const inputText = ref('')
const isStreaming = ref(false)
const msgContainer = ref<HTMLElement>()
const currentSessionId = ref<number | null>(null)
const sessions = ref<ChatSession[]>([])
const models = ref<AiModel[]>([])

interface UIMessage {
  role: 'user' | 'assistant'
  content: string
  streaming?: boolean
}
const messages = ref<UIMessage[]>([])

const quickQuestions = [
  '什么是机器学习？',
  '如何选择AI模型？',
  '什么是过拟合？',
  '如何调参？',
  '什么是Prompt工程？',
]

const onlineModels = computed(() => models.value.filter((m) => m.status === 'ONLINE'))
const canSend = computed(() => !isStreaming.value && !!inputText.value.trim() && !!selectedModel.value)

onMounted(async () => {
  await loadModels()
  await loadSessions()
})

function renderMarkdown(text: string): string {
  if (!text) return ''
  try { return marked.parse(text) as string } catch { return text.replace(/\n/g, '<br>') }
}

function formatDate(dateStr: string): string {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const now = new Date()
  const diff = now.getTime() - d.getTime()
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return `${Math.floor(diff / 60000)} 分钟前`
  if (diff < 86400000) return `${Math.floor(diff / 3600000)} 小时前`
  return d.toLocaleDateString()
}

async function loadModels() {
  try {
    const res = await aiApi.listModels()
    models.value = res.data || []
    if (onlineModels.value.length > 0 && !selectedModel.value) {
      selectedModel.value = onlineModels.value[0].modelName
    }
  } catch { /* ignore */ }
}

async function loadSessions() {
  try {
    const res = await aiApi.listSessions({ session_type: 'FREE_CHAT' })
    sessions.value = res.data || []
  } catch { /* ignore */ }
}

function createNewSession() {
  currentSessionId.value = null
  messages.value = []
  inputText.value = ''
}

function selectSession(session: ChatSession) {
  currentSessionId.value = session.id
  loadSessionMessages(session.id)
}

async function loadSessionMessages(sessionId: number) {
  try {
    const res = await aiApi.getSession(sessionId)
    if (res.data?.messages) {
      messages.value = res.data.messages.map((m) => ({
        role: m.role === 'USER' ? 'user' : 'assistant',
        content: m.content,
      }))
    }
  } catch { ElMessage.error('加载对话记录失败') }
}

function clearChat() {
  messages.value = []
  currentSessionId.value = null
}

async function sendMessage(text?: string) {
  const content = (text || inputText.value).trim()
  if (!content || !canSend.value) return

  messages.value.push({ role: 'user', content })
  inputText.value = ''
  messages.value.push({ role: 'assistant', content: '', streaming: true })
  await nextTick()
  scrollToBottom()
  isStreaming.value = true

  if (!currentSessionId.value) {
    try {
      const res = await aiApi.createSession({ title: content.slice(0, 30), session_type: 'FREE_CHAT' })
      currentSessionId.value = res.data.id
      loadSessions()
    } catch { /* continue without persistence */ }
  }

  try {
    const response = await fetch(
      `${import.meta.env.VITE_API_BASE_URL || ''}/api/ai/chat`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${localStorage.getItem('access_token')}`,
        },
        body: JSON.stringify({
          model: selectedModel.value,
          messages: [{ role: 'user', content }],
          session_id: currentSessionId.value,
        }),
      }
    )
    await processSSE(response)
  } catch (err: any) {
    ElMessage.error('请求失败: ' + (err.message || '未知错误'))
  } finally {
    isStreaming.value = false
    messages.value.forEach((m) => { if (m.streaming) m.streaming = false })
    loadSessions()
  }
}

async function processSSE(response: Response) {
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
        if (parsed.done || parsed.error) continue
        const delta = parsed.choices?.[0]?.delta?.content || ''
        const last = messages.value[messages.value.length - 1]
        if (last && last.role === 'assistant') last.content += delta
      } catch { /* ignore */ }
    }
    await nextTick()
    scrollToBottom()
  }
}

function scrollToBottom() {
  nextTick(() => {
    const el = msgContainer.value
    if (el) el.scrollTop = el.scrollHeight
  })
}
</script>

<style scoped>
.ai-chat-page {
  display: flex;
  height: calc(100vh - var(--topbar-height) - 48px);
  background: var(--bg-card);
  border-radius: var(--radius-md);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
}

/* Sidebar */
.chat-sidebar {
  width: 240px; min-width: 240px;
  background: var(--bg-primary);
  border-right: 1px solid var(--border-color);
  display: flex; flex-direction: column;
}
.sidebar-header {
  padding: 14px 16px;
  display: flex; align-items: center; justify-content: space-between;
  border-bottom: 1px solid var(--border-color);
}
.sidebar-header h3 { margin: 0; font-size: 14px; font-weight: 600; }
.session-list { flex: 1; overflow-y: auto; padding: 6px; }
.session-item {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 10px; border-radius: var(--radius-sm);
  cursor: pointer; transition: var(--transition); margin-bottom: 2px;
}
.session-item:hover { background: var(--sidebar-hover); }
.session-item.active { background: var(--sidebar-active); }
.session-icon { font-size: 14px; }
.session-info { display: flex; flex-direction: column; overflow: hidden; }
.session-title { font-size: 12px; font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.session-meta { font-size: 10px; color: var(--text-secondary); }
.no-sessions { text-align: center; padding: 32px 16px; color: var(--text-secondary); font-size: 12px; }

/* Main */
.chat-main { flex: 1; display: flex; flex-direction: column; min-width: 0; }
.chat-header {
  padding: 10px 16px; border-bottom: 1px solid var(--border-color);
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
}

/* Messages */
.chat-messages {
  flex: 1; overflow-y: auto; padding: 20px 24px; background: #fafbfc;
}
.empty-chat {
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  height: 100%; gap: 12px; color: var(--text-secondary);
}
.empty-icon { font-size: 48px; }
.empty-chat h3 { margin: 0; font-size: 20px; color: var(--text-primary); }
.empty-chat p { margin: 0; font-size: 14px; }
.quick-questions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; justify-content: center; }
.quick-tag { cursor: pointer; transition: var(--transition); }
.quick-tag:hover { transform: translateY(-1px); box-shadow: var(--shadow-sm); }

/* Bubbles */
.message-wrapper { display: flex; gap: 10px; margin-bottom: 18px; }
.msg-user { flex-direction: row-reverse; }
.message-avatar {
  width: 34px; height: 34px; border-radius: 50%;
  background: var(--bg-card); display: flex; align-items: center; justify-content: center;
  font-size: 16px; flex-shrink: 0; box-shadow: var(--shadow-sm);
}
.message-body { max-width: 75%; min-width: 80px; }
.message-content {
  padding: 10px 14px; border-radius: 12px; font-size: 14px; line-height: 1.7; word-break: break-word;
}
.msg-user .message-content { background: var(--primary-color); color: #fff; }
.msg-assistant .message-content { background: var(--bg-card); border: 1px solid var(--border-color); }
.message-content :deep(p) { margin: 0 0 8px; }
.message-content :deep(p:last-child) { margin-bottom: 0; }
.message-content :deep(pre) {
  background: #282c34; color: #abb2bf; padding: 10px 14px; border-radius: 8px;
  overflow-x: auto; font-size: 13px;
}
.message-content :deep(code) { font-family: 'Fira Code', monospace; font-size: 13px; }

.typing-indicator { display: flex; gap: 4px; padding: 4px 0; }
.typing-indicator .dot {
  width: 6px; height: 6px; border-radius: 50%; background: var(--text-secondary);
  animation: blink 1.4s infinite;
}
.typing-indicator .dot:nth-child(2) { animation-delay: 0.2s; }
.typing-indicator .dot:nth-child(3) { animation-delay: 0.4s; }
@keyframes blink { 0%,60%,100% { opacity: 0.2; } 30% { opacity: 1; } }

/* Input */
.chat-input-area {
  padding: 12px 16px; border-top: 1px solid var(--border-color);
  display: flex; gap: 10px; align-items: flex-end; background: var(--bg-card);
}
.chat-input-area :deep(.el-textarea) { flex: 1; }
</style>
