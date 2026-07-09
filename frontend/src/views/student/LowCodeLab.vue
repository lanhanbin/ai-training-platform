<template>
  <div class="low-code-lab">
    <!-- 顶部 -->
    <div class="lab-header">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/student/dashboard' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: '/student/courses' }">课程中心</el-breadcrumb-item>
        <el-breadcrumb-item>低代码实验</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="header-right" v-if="instance">
        <el-tag :type="instance.status === 'RUNNING' ? 'success' : 'warning'">
          {{ instance.status === 'RUNNING' ? '运行中' : instance.status === 'PAUSED' ? '已暂停' : instance.status === 'COMPLETED' ? '已完成' : '未开始' }}
        </el-tag>
        <el-button v-if="instance.status === 'RUNNING'" type="danger" size="small" @click="stopInstance">结束实验</el-button>
      </div>
    </div>

    <!-- 主体 -->
    <div class="lab-body" v-loading="loading">
      <!-- 实验选择 -->
      <div v-if="!instance" class="lab-start">
        <div class="start-card">
          <h3>选择低代码实验</h3>
          <el-input v-model="searchKeyword" placeholder="搜索实验..." clearable class="search-input" />
          <div class="exp-grid">
            <div v-for="exp in filteredExperiments" :key="exp.id" class="exp-card" @click="startExperiment(exp)">
              <div class="exp-card-top">
                <span class="module-tag">{{ moduleLabel(exp.module) }}</span>
                <el-tag size="small">{{ difficultyLabel(exp.difficulty) }}</el-tag>
              </div>
              <h4>{{ exp.title }}</h4>
              <p>{{ exp.description?.substring(0, 80) }}{{ exp.description?.length > 80 ? '...' : '' }}</p>
              <div class="exp-card-foot">
                <span><el-icon><Clock /></el-icon> {{ exp.estimatedMinutes }}分钟</span>
                <span v-if="exp.gpuRequired"><el-icon><Cpu /></el-icon> GPU</span>
              </div>
            </div>
          </div>
          <el-empty v-if="filteredExperiments.length === 0" description="暂无低代码实验" />
        </div>
      </div>

      <!-- 实验进行中：三栏布局 -->
      <div v-else class="lab-workspace">
        <!-- 左栏：文件树 + 资源 -->
        <div class="workspace-left">
          <el-tabs model-value="files" class="left-tabs">
            <el-tab-pane label="文件" name="files">
              <div class="file-tree">
                <div class="file-item folder">
                  <el-icon><Folder /></el-icon> workspace
                </div>
                <div class="file-item file active">
                  <el-icon><Document /></el-icon> main.py
                </div>
                <div class="file-item file">
                  <el-icon><Document /></el-icon> utils.py
                </div>
                <div class="file-item folder">
                  <el-icon><Folder /></el-icon> data
                </div>
              </div>
            </el-tab-pane>
            <el-tab-pane label="数据集" name="datasets">
              <div class="dataset-list">
                <div v-for="ds in datasets" :key="ds.id" class="dataset-item">
                  <el-icon><FolderOpened /></el-icon>
                  <span>{{ ds.name }}</span>
                  <span class="ds-size">{{ ds.totalSizeMb }}MB</span>
                </div>
                <el-empty v-if="datasets.length === 0" description="暂无关联数据集" :image-size="40" />
              </div>
            </el-tab-pane>
          </el-tabs>
        </div>

        <!-- 中栏：代码编辑器 -->
        <div class="workspace-center">
          <div class="editor-toolbar">
            <span class="editor-file">main.py</span>
            <div class="toolbar-actions">
              <el-button type="primary" size="small" :loading="runningCode" @click="runCode">
                <el-icon><VideoPlay /></el-icon> 运行
              </el-button>
              <el-button size="small" @click="resetCode">
                <el-icon><RefreshLeft /></el-icon> 重置
              </el-button>
            </div>
          </div>
          <div class="code-editor-area">
            <textarea
              v-model="codeContent"
              class="code-textarea"
              spellcheck="false"
              placeholder="# 在此编写Python代码..."
              :readonly="instance.status !== 'RUNNING'"
            ></textarea>
          </div>
        </div>

        <!-- 右栏：输出 + 指导 -->
        <div class="workspace-right">
          <el-tabs model-value="output" class="right-tabs">
            <el-tab-pane label="输出" name="output">
              <div class="output-console">
                <div v-if="outputLines.length === 0" class="output-placeholder">点击"运行"查看代码输出</div>
                <div v-for="(line, idx) in outputLines" :key="idx" :class="['output-line', line.type]">
                  {{ line.text }}
                </div>
                <div v-if="runningCode" class="output-line info">
                  <el-icon class="is-loading"><Loading /></el-icon> 执行中...
                </div>
              </div>
            </el-tab-pane>
            <el-tab-pane label="实验指导" name="guide">
              <div class="mini-guide markdown-body" v-html="renderedGuide"></div>
            </el-tab-pane>
            <el-tab-pane label="提交" name="submit">
              <div class="submit-panel">
                <h5>提交实验报告</h5>
                <el-input v-model="reportContent" type="textarea" :rows="10" placeholder="请总结实验过程和结果..." />
                <div class="submit-actions">
                  <el-button @click="saveReportDraft" :loading="savingReport">保存草稿</el-button>
                  <el-button type="primary" @click="doSubmitReport" :loading="submittingReport" :disabled="!reportContent.trim()">提交报告</el-button>
                </div>
                <div v-if="existingReport" class="report-status">
                  <el-tag :type="existingReport.status === 'SUBMITTED' ? 'success' : 'warning'" size="small">
                    {{ existingReport.status === 'SUBMITTED' ? '已提交' : existingReport.status === 'DRAFT' ? '草稿' : '已评分' }}
                  </el-tag>
                </div>
              </div>
            </el-tab-pane>
          </el-tabs>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Folder, FolderOpened, Clock, Cpu, VideoPlay, RefreshLeft, Loading } from '@element-plus/icons-vue'
import { labApi, type ExperimentItem, type ExperimentInstanceItem, type DatasetItem, type ExperimentReportItem } from '@/api/endpoints'

const route = useRoute()

const loading = ref(false)
const searchKeyword = ref('')
const experiments = ref<ExperimentItem[]>([])
const instance = ref<ExperimentInstanceItem | null>(null)
const datasets = ref<DatasetItem[]>([])
const existingReport = ref<ExperimentReportItem | null>(null)

const codeContent = ref(`# 实验代码模板
import numpy as np

# TODO: 在此实现实验逻辑
print("Hello, AI Lab!")

# 示例：创建一个数组
data = np.array([1, 2, 3, 4, 5])
print(f"数组: {data}")
print(f"均值: {data.mean()}")
`)
const outputLines = ref<Array<{ text: string; type: string }>>([])
const runningCode = ref(false)

const reportContent = ref('')
const savingReport = ref(false)
const submittingReport = ref(false)

const filteredExperiments = computed(() => {
  if (!searchKeyword.value) return experiments.value
  const kw = searchKeyword.value.toLowerCase()
  return experiments.value.filter(e => e.title.toLowerCase().includes(kw) || e.description?.toLowerCase().includes(kw))
})

const renderedGuide = computed(() => {
  if (!instance.value) return ''
  const exp = experiments.value.find(e => e.id === instance.value!.experimentId)
  return (exp?.guideContent || '暂无实验指导').replace(/\n/g, '<br>')
})

function moduleLabel(m: string) {
  const map: Record<string, string> = {
    AI_COGNITION: 'AI认知', DATA_PYTHON: '数据Python', ML_INTRO: '机器学习',
    DL_INTRO: '深度学习', AIGC_LLM: 'AIGC/LLM', AI_PLUS_X: 'AI+X'
  }
  return map[m] || m
}

function difficultyLabel(d: string) {
  const map: Record<string, string> = { BEGINNER: '入门', INTERMEDIATE: '中级', ADVANCED: '高级' }
  return map[d] || d
}

async function loadExperiments() {
  loading.value = true
  try {
    const res = await labApi.list({ labType: 'LOW_CODE', page: 1, pageSize: 50 })
    const data = (res as any)?.items || res
    experiments.value = data
  } catch (e) {
    console.error('加载实验失败:', e)
  } finally {
    loading.value = false
  }
}

async function startExperiment(exp: ExperimentItem) {
  try {
    const courseId = Number(route.query.courseId) || 1
    const res = await labApi.startExperiment(exp.id, { courseId })
    instance.value = res as any
    ElMessage.success('实验环境已启动')

    // 加载关联数据集
    try {
      const dsRes = await labApi.getExperimentDatasets(exp.id)
      datasets.value = dsRes as any || []
    } catch { datasets.value = [] }

    // 检查已有报告
    try {
      const reportRes = await labApi.getReport(instance.value!.id)
      existingReport.value = reportRes as any
      if (existingReport.value?.content) reportContent.value = existingReport.value.content
    } catch { existingReport.value = null }
  } catch (e: any) {
    ElMessage.error(e?.message || '启动实验失败')
  }
}

async function runCode() {
  if (!codeContent.value.trim()) return
  runningCode.value = true
  outputLines.value = []

  // 模拟代码执行（实际环境通过 WebSocket 连接 Jupyter Kernel）
  const lines = codeContent.value.split('\n')
  for (const line of lines) {
    await new Promise(r => setTimeout(r, 50 + Math.random() * 100))
    if (line.trim().startsWith('#')) {
      outputLines.value.push({ text: line, type: 'comment' })
    } else if (line.trim().startsWith('print(') || line.trim().startsWith('print ')) {
      const match = line.match(/print\((.*)\)/)
      outputLines.value.push({ text: match ? match[1].replace(/['"]/g, '') : line, type: 'output' })
    } else if (line.trim()) {
      outputLines.value.push({ text: `[执行] ${line}`, type: 'info' })
    }
  }

  // 模拟结果
  await new Promise(r => setTimeout(r, 300))
  outputLines.value.push({ text: '数组: [1 2 3 4 5]', type: 'output' })
  outputLines.value.push({ text: '均值: 3.0', type: 'output' })
  outputLines.value.push({ text: '', type: 'output' })
  outputLines.value.push({ text: '✅ 执行完成 (耗时: 0.8s)', type: 'success' })

  runningCode.value = false
}

function resetCode() {
  codeContent.value = `# 实验代码模板\nimport numpy as np\n\n# TODO: 在此实现实验逻辑\nprint("Hello, AI Lab!")\n`
  outputLines.value = []
}

async function stopInstance() {
  if (!instance.value) return
  try {
    await ElMessageBox.confirm('确认结束实验？', '提示', { type: 'warning' })
    const res = await labApi.stopInstance(instance.value.id)
    instance.value = res as any
    ElMessage.success('实验已结束')
  } catch { /* 取消 */ }
}

async function saveReportDraft() {
  if (!instance.value) return
  savingReport.value = true
  try {
    await labApi.saveReport(instance.value.id, { content: reportContent.value })
    ElMessage.success('报告已保存')
  } catch (e: any) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    savingReport.value = false
  }
}

async function doSubmitReport() {
  if (!instance.value) return
  submittingReport.value = true
  try {
    await labApi.saveReport(instance.value.id, { content: reportContent.value })
    await labApi.submitReport(instance.value.id)
    ElMessage.success('报告已提交')
  } catch (e: any) {
    ElMessage.error(e?.message || '提交失败')
  } finally {
    submittingReport.value = false
  }
}

onMounted(async () => {
  await loadExperiments()
})
</script>

<style scoped>
.low-code-lab { height: calc(100vh - 60px); display: flex; flex-direction: column; background: #1e1e1e; }

.lab-header { display: flex; justify-content: space-between; align-items: center; padding: 10px 20px; background: #252526; border-bottom: 1px solid #333; }
.lab-header :deep(.el-breadcrumb) { --el-breadcrumb-item-color: #aaa; }
.header-right { display: flex; align-items: center; gap: 10px; }

.lab-body { flex: 1; overflow: hidden; }

.lab-start { height: 100%; display: flex; align-items: center; justify-content: center; background: var(--el-bg-color); }
.start-card { width: 800px; padding: 30px; }
.start-card h3 { margin: 0 0 16px; text-align: center; }
.search-input { margin-bottom: 20px; }
.exp-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; max-height: 500px; overflow-y: auto; }
.exp-card { border: 1px solid var(--el-border-color-lighter); border-radius: 10px; padding: 16px; cursor: pointer; transition: all 0.2s; }
.exp-card:hover { border-color: var(--el-color-primary); box-shadow: 0 2px 8px rgba(64,158,255,0.1); }
.exp-card-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.module-tag { font-size: 11px; color: var(--el-color-primary); background: var(--el-color-primary-light-9); padding: 2px 8px; border-radius: 10px; }
.exp-card h4 { margin: 0 0 6px; font-size: 15px; }
.exp-card p { margin: 0 0 8px; font-size: 13px; color: var(--el-text-color-secondary); }
.exp-card-foot { display: flex; gap: 16px; font-size: 12px; color: var(--el-text-color-secondary); }
.exp-card-foot span { display: flex; align-items: center; gap: 3px; }

.lab-workspace { flex: 1; display: flex; overflow: hidden; }

.workspace-left { width: 200px; background: #252526; border-right: 1px solid #333; overflow-y: auto; }
.left-tabs :deep(.el-tabs__header) { margin: 0; padding: 0 8px; }
.left-tabs :deep(.el-tabs__item) { color: #aaa; font-size: 12px; }
.file-tree { padding: 8px; }
.file-item { display: flex; align-items: center; gap: 6px; padding: 4px 8px; border-radius: 4px; font-size: 13px; color: #ccc; cursor: pointer; }
.file-item:hover { background: #2a2d2e; }
.file-item.active { background: #37373d; }
.file-item.folder { color: #dcb67a; }
.dataset-list { padding: 8px; }
.dataset-item { display: flex; align-items: center; gap: 6px; padding: 6px 8px; font-size: 12px; color: #ccc; border-radius: 4px; cursor: pointer; }
.dataset-item:hover { background: #2a2d2e; }
.ds-size { margin-left: auto; color: #888; font-size: 11px; }

.workspace-center { flex: 1; display: flex; flex-direction: column; overflow: hidden; }
.editor-toolbar { display: flex; justify-content: space-between; align-items: center; padding: 6px 14px; background: #2d2d2d; border-bottom: 1px solid #333; }
.editor-file { color: #ccc; font-size: 13px; }
.toolbar-actions { display: flex; gap: 6px; }
.code-editor-area { flex: 1; overflow: hidden; }
.code-textarea { width: 100%; height: 100%; background: #1e1e1e; color: #d4d4d4; border: none; padding: 16px; font-family: 'Cascadia Code', 'Fira Code', 'JetBrains Mono', Consolas, monospace; font-size: 14px; line-height: 1.6; resize: none; outline: none; tab-size: 4; }

.workspace-right { width: 320px; background: #1e1e1e; border-left: 1px solid #333; overflow-y: auto; }
.right-tabs :deep(.el-tabs__header) { margin: 0; padding: 0 8px; background: #252526; }
.right-tabs :deep(.el-tabs__item) { color: #aaa; font-size: 12px; }
.output-console { padding: 10px; font-family: 'Cascadia Code', Consolas, monospace; font-size: 13px; min-height: 200px; }
.output-placeholder { color: #666; padding: 20px 0; text-align: center; }
.output-line { padding: 2px 0; white-space: pre-wrap; word-break: break-all; }
.output-line.output { color: #d4d4d4; }
.output-line.comment { color: #6a9955; }
.output-line.info { color: #569cd6; }
.output-line.success { color: #4ec9b0; }
.output-line.error { color: #f44747; }
.mini-guide { padding: 10px; color: #ccc; font-size: 13px; line-height: 1.7; }
.submit-panel { padding: 10px; }
.submit-panel h5 { margin: 0 0 10px; color: #ccc; }
.submit-actions { display: flex; gap: 8px; margin-top: 10px; }
.report-status { margin-top: 10px; }

.markdown-body :deep(a) { color: var(--el-color-primary); }
.markdown-body :deep(code) { background: #333; padding: 2px 6px; border-radius: 4px; color: #ce9178; }
</style>
