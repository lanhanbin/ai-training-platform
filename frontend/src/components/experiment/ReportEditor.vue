<template>
  <div class="report-editor">
    <!-- 头部 -->
    <div class="editor-header">
      <div class="header-left">
        <h4>实验报告</h4>
        <span class="save-indicator" :class="{ saving: isSaving }">
          {{ isSaving ? '保存中...' : lastSaved ? `已保存 ${lastSaved}` : '未保存' }}
        </span>
      </div>
      <div class="header-right">
        <el-button-group>
          <el-button size="small" :type="mode === 'edit' ? 'primary' : 'default'" @click="mode = 'edit'">
            编辑
          </el-button>
          <el-button size="small" :type="mode === 'preview' ? 'primary' : 'default'" @click="mode = 'preview'">
            预览
          </el-button>
        </el-button-group>
        <span class="word-count">{{ wordCount }} 字</span>
      </div>
    </div>

    <!-- 模板结构化字段 -->
    <div v-if="template" class="editor-template">
      <div class="template-field">
        <label>{{ template.titleLabel || '报告标题' }}</label>
        <el-input v-model="report.title" placeholder="请输入报告标题" maxlength="100" show-word-limit />
      </div>
      <div v-if="template.showAbstract" class="template-field">
        <label>{{ template.abstractLabel || '摘要' }}</label>
        <el-input v-model="report.abstract" type="textarea" :rows="2" placeholder="简要描述实验目标和结论" maxlength="300" show-word-limit />
      </div>
    </div>

    <!-- 编辑区 -->
    <div v-if="mode === 'edit'" class="editor-body">
      <!-- 工具栏 -->
      <div class="editor-toolbar">
        <el-button size="small" text @click="insertMarkdown('**', '**')" title="加粗"><b>B</b></el-button>
        <el-button size="small" text @click="insertMarkdown('*', '*')" title="斜体"><i>I</i></el-button>
        <el-button size="small" text @click="insertMarkdown('~~', '~~')" title="删除线"><s>S</s></el-button>
        <el-divider direction="vertical" />
        <el-button size="small" text @click="insertMarkdown('# ', '')" title="标题1">H1</el-button>
        <el-button size="small" text @click="insertMarkdown('## ', '')" title="标题2">H2</el-button>
        <el-button size="small" text @click="insertMarkdown('### ', '')" title="标题3">H3</el-button>
        <el-divider direction="vertical" />
        <el-button size="small" text @click="insertMarkdown('- ', '')" title="无序列表">•</el-button>
        <el-button size="small" text @click="insertMarkdown('1. ', '')" title="有序列表">1.</el-button>
        <el-button size="small" text @click="insertMarkdown('> ', '')" title="引用">"</el-button>
        <el-divider direction="vertical" />
        <el-button size="small" text @click="insertMarkdown('`', '`')" title="行内代码">&lt;/&gt;</el-button>
        <el-button size="small" text @click="insertMarkdown('\n```\n', '\n```\n')" title="代码块">{ }</el-button>
        <el-button size="small" text @click="insertMarkdown('\n---\n', '')" title="分割线">—</el-button>
        <el-button size="small" text @click="insertScreenshot" title="插入截图">🖼</el-button>
      </div>

      <!-- 编辑区 -->
      <textarea
        ref="textareaRef"
        v-model="report.content"
        class="editor-textarea"
        placeholder="在此撰写实验报告内容，支持 Markdown 格式...

可以粘贴截图（Ctrl+V），图片会自动嵌入。"
        @keydown="handleKeydown"
        @paste="handlePaste"
      ></textarea>
    </div>

    <!-- 预览区 -->
    <div v-else class="editor-preview">
      <div v-if="!report.title && !report.abstract && !report.content" class="preview-empty">
        <el-empty description="暂无内容" :image-size="60" />
      </div>
      <div v-else class="markdown-body">
        <h1 v-if="report.title">{{ report.title }}</h1>
        <blockquote v-if="report.abstract">{{ report.abstract }}</blockquote>
        <div v-html="renderedContent"></div>
      </div>
    </div>

    <!-- 底部操作 -->
    <div class="editor-footer">
      <el-button @click="resetReport">重置</el-button>
      <el-button type="primary" @click="submitReport" :loading="submitting">提交报告</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { marked } from 'marked'
import hljs from 'highlight.js'

// ============ Types ============
export interface ReportTemplate {
  titleLabel?: string
  abstractLabel?: string
  showAbstract?: boolean
  sections?: Array<{ label: string; key: string; placeholder?: string }>
}

export interface ReportData {
  title: string
  abstract: string
  content: string
  images?: string[]
}

// ============ Props ============
const props = withDefaults(defineProps<{
  initialReport?: ReportData
  template?: ReportTemplate | null
  storageKey?: string        // localStorage key for auto-save
  autoSaveInterval?: number  // debounce ms
}>(), {
  initialReport: () => ({ title: '', abstract: '', content: '' }),
  autoSaveInterval: 3000,
})

// ============ Emits ============
const emit = defineEmits<{
  submit: [report: ReportData]
  save: [report: ReportData]
}>()

// ============ State ============
const mode = ref<'edit' | 'preview'>('edit')
const textareaRef = ref<HTMLTextAreaElement>()
const isSaving = ref(false)
const lastSaved = ref('')
const submitting = ref(false)

const report = ref<ReportData>({
  title: props.initialReport?.title || '',
  abstract: props.initialReport?.abstract || '',
  content: props.initialReport?.content || '',
  images: props.initialReport?.images || [],
})

// ============ Computed ============
const wordCount = computed(() => {
  const text = [report.value.title, report.value.abstract, report.value.content].join(' ')
  return text.replace(/\s+/g, '').length
})

const renderedContent = computed(() => {
  if (!report.value.content) return ''
  return marked.parse(report.value.content) as string
})

// ============ Auto-save ============
let saveTimer: ReturnType<typeof setTimeout> | null = null

watch(
  () => [report.value.title, report.value.abstract, report.value.content],
  () => {
    if (!props.storageKey) return
    if (saveTimer) clearTimeout(saveTimer)
    isSaving.value = true
    saveTimer = setTimeout(() => {
      autoSave()
    }, props.autoSaveInterval)
  },
  { deep: true }
)

function autoSave() {
  try {
    localStorage.setItem(props.storageKey!, JSON.stringify(report.value))
    lastSaved.value = new Date().toLocaleTimeString()
    emit('save', { ...report.value })
  } catch { /* ignore */ }
  isSaving.value = false
}

function loadAutoSave() {
  if (!props.storageKey) return
  try {
    const saved = localStorage.getItem(props.storageKey)
    if (saved) {
      const data = JSON.parse(saved) as ReportData
      if (data.title || data.content) {
        report.value = data
      }
    }
  } catch { /* ignore */ }
}

// ============ Methods ============
function insertMarkdown(prefix: string, suffix: string) {
  const ta = textareaRef.value
  if (!ta) return

  const start = ta.selectionStart
  const end = ta.selectionEnd
  const text = report.value.content
  const selected = text.substring(start, end)

  report.value.content =
    text.substring(0, start) + prefix + selected + suffix + text.substring(end)

  nextTick(() => {
    ta.focus()
    const newPos = start + prefix.length + selected.length + suffix.length
    ta.setSelectionRange(newPos, newPos)
  })
}

function insertScreenshot() {
  // 提示用户使用 Ctrl+V 粘贴
  insertMarkdown('![截图](', ')')
}

async function handlePaste(e: ClipboardEvent) {
  const items = e.clipboardData?.items
  if (!items) return

  for (const item of items) {
    if (item.type.startsWith('image/')) {
      e.preventDefault()
      const blob = item.getAsFile()
      if (!blob) continue

      // 转 base64 嵌入
      const reader = new FileReader()
      reader.onload = () => {
        const base64 = reader.result as string
        const imgMarkdown = `![粘贴图片](${base64})`
        insertMarkdown(imgMarkdown, '')
        if (!report.value.images) report.value.images = []
        report.value.images.push(base64)
      }
      reader.readAsDataURL(blob)
      break
    }
  }
}

function handleKeydown(e: KeyboardEvent) {
  // Tab 缩进
  if (e.key === 'Tab') {
    e.preventDefault()
    insertMarkdown('  ', '')
  }
}

function resetReport() {
  report.value = { title: '', abstract: '', content: '', images: [] }
  if (props.storageKey) {
    localStorage.removeItem(props.storageKey)
  }
}

function submitReport() {
  submitting.value = true
  emit('submit', { ...report.value })
  // 外层控制提交状态重置
  setTimeout(() => { submitting.value = false }, 2000)
}

// ============ Lifecycle ============
onMounted(() => {
  loadAutoSave()
})
</script>

<style scoped>
.report-editor {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

.editor-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #ebeef5;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-left h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.save-indicator {
  font-size: 12px;
  color: #67c23a;
}

.save-indicator.saving {
  color: #e6a23c;
  animation: pulse 1s infinite;
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.word-count {
  font-size: 12px;
  color: #909399;
}

/* 模板字段 */
.editor-template {
  padding: 12px 16px;
  border-bottom: 1px solid #ebeef5;
}

.template-field {
  margin-bottom: 10px;
}

.template-field label {
  display: block;
  font-size: 12px;
  color: #909399;
  margin-bottom: 4px;
}

/* 工具栏 */
.editor-toolbar {
  display: flex;
  align-items: center;
  padding: 6px 12px;
  border-bottom: 1px solid #ebeef5;
  background: #fafafa;
  gap: 2px;
  flex-wrap: wrap;
}

.editor-toolbar .el-button {
  min-width: 28px;
  height: 28px;
  padding: 0 6px;
  font-size: 12px;
}

.editor-toolbar .el-divider {
  height: 20px;
}

/* 编辑区 */
.editor-textarea {
  flex: 1;
  width: 100%;
  border: none;
  padding: 16px;
  font-size: 14px;
  line-height: 1.8;
  font-family: 'SF Mono', 'Menlo', 'Monaco', 'Consolas', monospace;
  resize: none;
  outline: none;
  color: #303133;
}

.editor-textarea::placeholder {
  color: #c0c4cc;
}

/* 预览区 */
.editor-preview {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
}

.preview-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 200px;
}

.editor-preview .markdown-body :deep(h1) { font-size: 1.6em; margin-bottom: 0.5em; }
.editor-preview .markdown-body :deep(blockquote) { border-left: 3px solid #409eff; padding: 4px 12px; margin: 8px 0; background: #ecf5ff; color: #606266; }
.editor-preview .markdown-body :deep(img) { max-width: 100%; border-radius: 4px; }
.editor-preview .markdown-body :deep(pre) { background: #2d3748; color: #e2e8f0; padding: 12px; border-radius: 6px; overflow-x: auto; }
.editor-preview .markdown-body :deep(code) { background: #f5f7fa; padding: 2px 5px; border-radius: 3px; font-size: 0.9em; }

/* 底部 */
.editor-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid #ebeef5;
}

.editor-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
</style>
