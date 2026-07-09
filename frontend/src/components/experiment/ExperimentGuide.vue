<template>
  <div class="experiment-guide">
    <!-- 顶部标题栏 -->
    <div class="guide-header">
      <div class="guide-title-section">
        <h3 class="guide-title">{{ title || '实验指导书' }}</h3>
        <el-tag v-if="progress" size="small" :type="progress === 100 ? 'success' : 'warning'">
          进度 {{ progress }}%
        </el-tag>
      </div>
      <el-button-group class="guide-toolbar">
        <el-button size="small" @click="toggleOutline" :type="showOutline ? 'primary' : 'default'">
          目录
        </el-button>
        <el-button size="small" @click="expandAll">展开全部</el-button>
        <el-button size="small" @click="collapseAll">折叠全部</el-button>
      </el-button-group>
    </div>

    <div class="guide-body">
      <!-- 左侧步骤导航 -->
      <transition name="slide">
        <div v-if="showOutline" class="guide-outline">
          <div
            v-for="(step, idx) in steps"
            :key="idx"
            class="outline-item"
            :class="{
              active: currentStep === idx,
              completed: completedSteps.has(idx),
            }"
            @click="scrollToStep(idx)"
          >
            <span class="step-indicator">
              <el-icon v-if="completedSteps.has(idx)" color="#67c23a"><Check /></el-icon>
              <span v-else>{{ idx + 1 }}</span>
            </span>
            <span class="step-label">{{ step.title || `步骤 ${idx + 1}` }}</span>
          </div>
        </div>
      </transition>

      <!-- 右侧内容渲染 -->
      <div class="guide-content" ref="contentRef">
        <!-- 加载中 -->
        <div v-if="loading" class="guide-loading">
          <el-icon class="is-loading" :size="32"><Loading /></el-icon>
          <p>正在加载实验指导书...</p>
        </div>

        <!-- 加载失败 -->
        <div v-else-if="error" class="guide-error">
          <el-result icon="error" title="加载失败" :sub-title="error">
            <template #extra>
              <el-button type="primary" @click="reload">重新加载</el-button>
            </template>
          </el-result>
        </div>

        <!-- 空内容 -->
        <div v-else-if="!content && steps.length === 0" class="guide-empty">
          <el-empty description="暂无实验指导书内容" />
        </div>

        <!-- Markdown 渲染 -->
        <div v-else class="markdown-body" v-html="renderedContent"></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, nextTick } from 'vue'
import { Check, Loading } from '@element-plus/icons-vue'
import { marked } from 'marked'
import hljs from 'highlight.js'
import 'highlight.js/styles/github.css'

// ============ Types ============
export interface GuideStep {
  title: string
  content: string
  anchor?: string
}

// ============ Props ============
const props = withDefaults(defineProps<{
  title?: string
  content?: string       // Markdown 原始文本
  steps?: GuideStep[]    // 分步骤结构
  progress?: number       // 0-100
  currentStep?: number   // 当前步骤索引
  completedSteps?: Set<number>
  sourceUrl?: string     // 远程 .md 地址
  autoLoad?: boolean
}>(), {
  title: '实验指导书',
  steps: () => [],
  progress: 0,
  currentStep: 0,
  completedSteps: () => new Set(),
  autoLoad: true,
})

// ============ Emits ============
const emit = defineEmits<{
  stepChange: [index: number]
  loaded: [content: string]
}>()

// ============ State ============
const showOutline = ref(true)
const loading = ref(false)
const error = ref('')
const contentRef = ref<HTMLElement>()

// ============ Markdown 配置 ============
marked.setOptions({
  breaks: true,
  gfm: true,
})

// 配置 marked 渲染器以实现代码高亮
const renderer = new marked.Renderer()
renderer.code = function (code: string, lang?: string) {
  if (lang && hljs.getLanguage(lang)) {
    try {
      return `<pre><code class="hljs language-${lang}">${hljs.highlight(code, { language: lang }).value}</code></pre>`
    } catch { /* fallthrough */ }
  }
  return `<pre><code class="hljs">${hljs.highlightAuto(code).value}</code></pre>`
}
marked.use({ renderer })

// ============ Computed ============
const renderedContent = computed(() => {
  const source = props.content || props.steps.map(s => s.content).join('\n\n')
  if (!source) return '<p>暂无内容</p>'
  return marked.parse(source) as string
})

// ============ Methods ============
async function reload() {
  error.value = ''
  if (props.sourceUrl) {
    await loadFromUrl(props.sourceUrl)
  }
}

async function loadFromUrl(url: string) {
  loading.value = true
  error.value = ''
  try {
    const resp = await fetch(url)
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`)
    const text = await resp.text()
    emit('loaded', text)
  } catch (e: any) {
    error.value = e.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function scrollToStep(idx: number) {
  emit('stepChange', idx)
  if (props.steps[idx]?.anchor) {
    const el = contentRef.value?.querySelector(`#${props.steps[idx].anchor}`)
    el?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

function toggleOutline() {
  showOutline.value = !showOutline.value
}

function expandAll() {
  contentRef.value?.querySelectorAll('details').forEach(d => d.setAttribute('open', ''))
}

function collapseAll() {
  contentRef.value?.querySelectorAll('details').forEach(d => d.removeAttribute('open'))
}

// ============ Lifecycle ============
onMounted(() => {
  if (props.autoLoad && props.sourceUrl) {
    loadFromUrl(props.sourceUrl)
  }
})
</script>

<style scoped>
.experiment-guide {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

.guide-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #ebeef5;
  flex-shrink: 0;
}

.guide-title-section {
  display: flex;
  align-items: center;
  gap: 10px;
}

.guide-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

.guide-body {
  display: flex;
  flex: 1;
  overflow: hidden;
}

.guide-outline {
  width: 200px;
  flex-shrink: 0;
  border-right: 1px solid #ebeef5;
  overflow-y: auto;
  padding: 8px 0;
  background: #fafafa;
}

.outline-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  cursor: pointer;
  font-size: 13px;
  color: #606266;
  transition: all 0.2s;
  border-left: 3px solid transparent;
}

.outline-item:hover {
  background: #ecf5ff;
  color: #409eff;
}

.outline-item.active {
  background: #ecf5ff;
  color: #409eff;
  border-left-color: #409eff;
  font-weight: 600;
}

.outline-item.completed {
  color: #67c23a;
}

.step-indicator {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #e4e7ed;
  font-size: 12px;
  flex-shrink: 0;
}

.outline-item.active .step-indicator {
  background: #409eff;
  color: #fff;
}

.outline-item.completed .step-indicator {
  background: #67c23a;
}

.step-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.guide-content {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
}

.guide-loading,
.guide-error,
.guide-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 300px;
}

/* Markdown 样式 */
.markdown-body :deep(h1) { font-size: 1.8em; margin: 0.8em 0 0.5em; border-bottom: 2px solid #409eff; padding-bottom: 0.3em; color: #303133; }
.markdown-body :deep(h2) { font-size: 1.5em; margin: 0.7em 0 0.4em; border-bottom: 1px solid #e4e7ed; padding-bottom: 0.3em; color: #303133; }
.markdown-body :deep(h3) { font-size: 1.25em; margin: 0.6em 0 0.3em; color: #303133; }
.markdown-body :deep(p) { line-height: 1.8; margin: 0.8em 0; color: #606266; }
.markdown-body :deep(code) { background: #f5f7fa; padding: 2px 6px; border-radius: 4px; font-size: 0.9em; color: #e6a23c; }
.markdown-body :deep(pre) { background: #2d3748; padding: 16px; border-radius: 8px; overflow-x: auto; }
.markdown-body :deep(pre code) { background: none; color: #e2e8f0; padding: 0; font-size: 0.88em; line-height: 1.6; }
.markdown-body :deep(blockquote) { border-left: 4px solid #409eff; margin: 1em 0; padding: 0.5em 1em; background: #ecf5ff; border-radius: 0 4px 4px 0; color: #606266; }
.markdown-body :deep(img) { max-width: 100%; border-radius: 6px; margin: 1em 0; }
.markdown-body :deep(ul), .markdown-body :deep(ol) { padding-left: 1.5em; line-height: 1.8; color: #606266; }
.markdown-body :deep(table) { border-collapse: collapse; width: 100%; margin: 1em 0; }
.markdown-body :deep(th), .markdown-body :deep(td) { border: 1px solid #dcdfe6; padding: 8px 12px; text-align: left; }
.markdown-body :deep(th) { background: #f5f7fa; font-weight: 600; }

/* 过渡动画 */
.slide-enter-active, .slide-leave-active { transition: all 0.3s ease; }
.slide-enter-from, .slide-leave-to { transform: translateX(-20px); opacity: 0; }
</style>
