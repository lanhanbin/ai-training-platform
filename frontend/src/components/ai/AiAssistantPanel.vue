<template>
  <Teleport to="body">
    <Transition name="panel">
      <div v-if="visible" class="ai-panel-overlay" @click.self="close">
        <div class="ai-panel">
          <!-- 面板头部 -->
          <div class="panel-header">
            <div class="panel-title">
              <span class="panel-icon">🎓</span>
              <div>
                <h4>AI 助教 · 小智</h4>
                <span class="panel-subtitle">苏格拉底式引导，帮你自主发现答案</span>
              </div>
            </div>
            <el-button :icon="Close" circle size="small" @click="close" />
          </div>

          <!-- 快速问题 -->
          <div class="quick-bar" v-if="messages.length === 0">
            <span class="quick-label">常见问题：</span>
            <el-tag
              v-for="q in quickQs"
              :key="q"
              class="quick-item"
              size="small"
              @click="ask(q)"
            >
              {{ q }}
            </el-tag>
          </div>

          <!-- 消息列表 -->
          <div class="panel-messages" ref="panelMsgs">
            <div v-if="messages.length === 0" class="panel-empty">
              <p>👋 你好！我是 AI 助教小智。</p>
              <p>有问题随时问我，我会引导你找到答案，而不是直接告诉你 😊</p>
            </div>

            <div
              v-for="(msg, idx) in messages"
              :key="idx"
              class="panel-msg"
              :class="{ 'is-user': msg.role === 'user' }"
            >
              <div class="panel-msg-avatar">
                {{ msg.role === 'user' ? '👤' : '🎓' }}
              </div>
              <div class="panel-msg-bubble" v-html="renderText(msg.content)" />
            </div>

            <div v-if="streaming" class="panel-msg">
              <div class="panel-msg-avatar">🎓</div>
              <div class="panel-msg-bubble typing">
                <span class="dot"></span><span class="dot"></span><span class="dot"></span>
              </div>
            </div>
          </div>

          <!-- 建议操作 -->
          <div class="panel-suggestions" v-if="suggestions.length > 0">
            <el-button
              v-for="s in suggestions"
              :key="s"
              size="small"
              text
              @click="ask(s)"
            >
              {{ s }}
            </el-button>
          </div>

          <!-- 输入区 -->
          <div class="panel-input">
            <el-input
              v-model="input"
              placeholder="输入你的问题..."
              size="small"
              :disabled="streaming"
              @keydown.enter="ask()"
            >
              <template #append>
                <el-button
                  :icon="Promotion"
                  :loading="streaming"
                  :disabled="!input.trim() || streaming"
                  @click="ask()"
                />
              </template>
            </el-input>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup lang="ts">
import { ref, nextTick } from 'vue'
import { Close, Promotion } from '@element-plus/icons-vue'
import { aiApi } from '@/api/endpoints'

// ========== Props & Emits ==========
defineProps<{ visible: boolean }>()
const emit = defineEmits<{ close: [] }>()

// ========== 状态 ==========
const input = ref('')
const streaming = ref(false)
const panelMsgs = ref<HTMLElement>()
const suggestions = ref<string[]>([])

interface PanelMessage {
  role: 'user' | 'assistant'
  content: string
}

const messages = ref<PanelMessage[]>([])

const quickQs = [
  '什么是机器学习？',
  '如何选择AI模型？',
  '什么是过拟合？',
  '如何调参？',
  '什么是Prompt工程？',
]

// ========== 方法 ==========
function renderText(text: string): string {
  if (!text) return ''
  return text.replace(/\n/g, '<br>').replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
}

function close() {
  emit('close')
}

async function ask(question?: string) {
  const q = (question || input.value).trim()
  if (!q || streaming.value) return

  input.value = ''
  messages.value.push({ role: 'user', content: q })
  messages.value.push({ role: 'assistant', content: '' })
  streaming.value = true
  suggestions.value = []

  await nextTick()
  scrollToBottom()

  try {
    const res = await aiApi.assistant(q)
    const data = res.data

    // 更新最后一条 assistant 消息
    const lastMsg = messages.value[messages.value.length - 1]
    if (lastMsg && lastMsg.role === 'assistant') {
      lastMsg.content = data.response
    }

    if (data.suggestions?.length) {
      suggestions.value = data.suggestions
    }

    await nextTick()
    scrollToBottom()
  } catch (err: any) {
    const lastMsg = messages.value[messages.value.length - 1]
    if (lastMsg && lastMsg.role === 'assistant') {
      lastMsg.content = '抱歉，AI 助教暂时不可用。请稍后再试或联系老师。'
    }
  } finally {
    streaming.value = false
  }
}

function scrollToBottom() {
  nextTick(() => {
    const el = panelMsgs.value
    if (el) {
      el.scrollTop = el.scrollHeight
    }
  })
}
</script>

<style scoped>
.ai-panel-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.3);
  z-index: 1000;
  display: flex;
  align-items: flex-end;
  justify-content: flex-end;
}

.ai-panel {
  position: fixed;
  bottom: 100px;
  right: 32px;
  width: 420px;
  max-height: 600px;
  background: var(--bg-card);
  border-radius: 16px;
  box-shadow: 0 8px 40px rgba(0, 0, 0, 0.15);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  z-index: 1001;
}

/* ===== 头部 ===== */
.panel-header {
  padding: 16px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--border-color);
  background: linear-gradient(135deg, #e8eaf6, #c5cae9);
}
.panel-title {
  display: flex;
  align-items: center;
  gap: 10px;
}
.panel-title h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #283593;
}
.panel-icon { font-size: 24px; }
.panel-subtitle {
  font-size: 11px;
  color: #5c6bc0;
}

/* ===== 快捷问题 ===== */
.quick-bar {
  padding: 10px 16px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  border-bottom: 1px solid var(--border-color);
  background: #fafafa;
}
.quick-label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-right: 4px;
}
.quick-item {
  cursor: pointer;
  transition: var(--transition);
}
.quick-item:hover { transform: translateY(-1px); }

/* ===== 消息区 ===== */
.panel-messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  max-height: 320px;
  min-height: 120px;
}

.panel-empty {
  text-align: center;
  color: var(--text-secondary);
  font-size: 13px;
  padding: 20px;
  line-height: 2;
}

.panel-msg {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.panel-msg.is-user { flex-direction: row-reverse; }

.panel-msg-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--bg-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  flex-shrink: 0;
}

.panel-msg-bubble {
  max-width: 80%;
  padding: 8px 14px;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.6;
  background: var(--bg-primary);
  border: 1px solid var(--border-color);
}

.panel-msg.is-user .panel-msg-bubble {
  background: var(--primary-color);
  color: #fff;
  border: none;
}

.panel-msg-bubble.typing {
  display: flex;
  gap: 4px;
  padding: 12px 16px;
}
.panel-msg-bubble.typing .dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--text-secondary);
  animation: blink 1.4s infinite;
}
.panel-msg-bubble.typing .dot:nth-child(2) { animation-delay: 0.2s; }
.panel-msg-bubble.typing .dot:nth-child(3) { animation-delay: 0.4s; }

@keyframes blink {
  0%, 60%, 100% { opacity: 0.2; }
  30% { opacity: 1; }
}

/* ===== 建议操作 ===== */
.panel-suggestions {
  padding: 0 16px 8px;
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

/* ===== 输入区 ===== */
.panel-input {
  padding: 10px 16px 14px;
  border-top: 1px solid var(--border-color);
}

/* ===== 过渡动画 ===== */
.panel-enter-active, .panel-leave-active {
  transition: all 0.25s ease;
}
.panel-enter-from, .panel-leave-to {
  opacity: 0;
  transform: translateY(20px) scale(0.96);
}
</style>
