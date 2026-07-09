<template>
  <div class="zero-code-lab">
    <!-- 顶部面包屑 -->
    <div class="lab-header">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/student/dashboard' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: '/student/courses' }">课程中心</el-breadcrumb-item>
        <el-breadcrumb-item>实验中心</el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <!-- 主体：左文右境 -->
    <div class="lab-body" v-loading="loading">
      <!-- 左侧：实验指导 -->
      <div class="lab-left">
        <div class="guide-panel">
          <div class="guide-header">
            <h3>
              <el-icon><Document /></el-icon>
              实验指导书
            </h3>
            <el-tag :type="statusTagType" size="small">{{ statusLabel }}</el-tag>
          </div>
          <div class="guide-content markdown-body" v-html="renderedGuide"></div>
        </div>
      </div>

      <!-- 右侧：实验操作区 -->
      <div class="lab-right">
        <!-- 实验选择器（未开始实验时） -->
        <div v-if="!instance && !showSelector" class="lab-start">
          <div class="empty-state">
            <el-empty description="选择实验开始操作">
              <el-button type="primary" @click="showSelector = true">
                <el-icon><Guide /></el-icon> 选择实验
              </el-button>
            </el-empty>
          </div>
        </div>

        <!-- 实验选择面板 -->
        <div v-if="showSelector && !instance" class="experiment-selector">
          <h4>可用的零代码实验</h4>
          <el-input v-model="searchKeyword" placeholder="搜索实验..." clearable class="search-input" />
          <el-scrollbar height="400px">
            <div v-for="exp in filteredExperiments" :key="exp.id" class="exp-card" @click="startExperiment(exp)">
              <div class="exp-card-header">
                <span class="exp-title">{{ exp.title }}</span>
                <el-tag size="small">{{ exp.difficulty === 'BEGINNER' ? '入门' : exp.difficulty === 'INTERMEDIATE' ? '中级' : '高级' }}</el-tag>
              </div>
              <div class="exp-meta">
                <span><el-icon><Clock /></el-icon> {{ exp.estimatedMinutes }}分钟</span>
                <span v-if="exp.gpuRequired"><el-icon><Cpu /></el-icon> GPU</span>
              </div>
              <p class="exp-desc">{{ exp.description?.substring(0, 100) }}{{ exp.description?.length > 100 ? '...' : '' }}</p>
            </div>
            <el-empty v-if="filteredExperiments.length === 0" description="暂无匹配的实验" />
          </el-scrollbar>
        </div>

        <!-- 实验进行中 -->
        <div v-if="instance" class="experiment-active">
          <!-- 状态栏 -->
          <div class="status-bar">
            <div class="status-info">
              <el-tag :type="instanceStatusType">{{ instanceStatusLabel }}</el-tag>
              <span class="time-used" v-if="instance.startedAt">
                <el-icon><Timer /></el-icon> {{ formatTime(instance.timeSpent) }}
              </span>
            </div>
            <div class="status-actions">
              <el-button v-if="instance.status === 'PAUSED'" type="success" size="small" @click="resumeInstance">
                <el-icon><VideoPlay /></el-icon> 继续
              </el-button>
              <el-button v-if="instance.status === 'RUNNING'" type="warning" size="small" @click="pauseInstance">
                <el-icon><VideoPause /></el-icon> 暂停
              </el-button>
              <el-button v-if="instance.status === 'RUNNING' || instance.status === 'PAUSED'" type="danger" size="small" @click="stopInstance">
                <el-icon><SwitchButton /></el-icon> 结束
              </el-button>
            </div>
          </div>

          <!-- 参数面板 -->
          <div class="params-panel" v-if="currentExperiment?.params?.length">
            <h5><el-icon><Setting /></el-icon> 实验参数</h5>
            <div v-for="param in currentExperiment.params" :key="param.id" class="param-item">
              <label>{{ param.paramLabel }} <span v-if="param.description" class="param-hint">({{ param.description }})</span></label>

              <!-- 滑块 -->
              <div v-if="param.paramType === 'SLIDER'" class="param-control">
                <el-slider v-model="formParams[param.paramKey]" :min="Number(param.minValue || 0)" :max="Number(param.maxValue || 100)" :step="Number(param.step || 1)" show-input :disabled="instance.status !== 'RUNNING'" />
              </div>

              <!-- 下拉 -->
              <div v-else-if="param.paramType === 'DROPDOWN'" class="param-control">
                <el-select v-model="formParams[param.paramKey]" :disabled="instance.status !== 'RUNNING'" style="width: 100%">
                  <el-option v-for="opt in parseOptions(param.options)" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </div>

              <!-- 开关 -->
              <div v-else-if="param.paramType === 'TOGGLE'" class="param-control">
                <el-switch v-model="formParams[param.paramKey]" :disabled="instance.status !== 'RUNNING'" />
              </div>

              <!-- 输入 -->
              <div v-else-if="param.paramType === 'INPUT'" class="param-control">
                <el-input v-model="formParams[param.paramKey]" :disabled="instance.status !== 'RUNNING'" />
              </div>
            </div>
            <el-button v-if="instance.status === 'RUNNING'" type="primary" size="small" @click="applyParams" class="apply-btn">
              应用参数
            </el-button>
          </div>

          <!-- 结果展示区 -->
          <div class="result-panel" v-if="instance.status === 'COMPLETED'">
            <h5><el-icon><DataAnalysis /></el-icon> 实验结果</h5>
            <div class="result-placeholder">
              <el-alert title="实验已完成" type="success" :closable="false" show-icon>
                <template #default>
                  <p>耗时: {{ formatTime(instance.timeSpent) }}</p>
                  <p v-if="instance.score">得分: {{ instance.score }} 分</p>
                  <div class="result-actions">
                    <el-button type="primary" size="small" @click="openReport">撰写实验报告</el-button>
                    <el-button size="small" @click="retryExperiment">重新实验</el-button>
                  </div>
                </template>
              </el-alert>
            </div>
          </div>

          <!-- 连接信息（零代码实验一般没有代码环境，展示参数调整结果） -->
          <div v-if="instance.accessUrl && instance.status === 'RUNNING'" class="env-info">
            <el-alert type="info" :closable="false" show-icon>
              <template #title>实验环境就绪</template>
              容器: {{ instance.containerId }}｜可通过参数面板进行调整和观察
            </el-alert>
          </div>
        </div>
      </div>
    </div>

    <!-- 报告弹窗 -->
    <el-dialog v-model="reportDialogVisible" title="实验报告" width="700px" :close-on-click-modal="false">
      <el-form label-position="top">
        <el-form-item label="实验内容">
          <el-input v-model="reportForm.content" type="textarea" :rows="12" placeholder="请撰写实验报告..." />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="saveReport" :loading="savingReport">保存草稿</el-button>
        <el-button type="primary" @click="doSubmitReport" :loading="submittingReport">提交报告</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Guide, Clock, Cpu, Timer, VideoPlay, VideoPause, SwitchButton, Setting, DataAnalysis } from '@element-plus/icons-vue'
import { labApi, type ExperimentItem, type ExperimentInstanceItem } from '@/api/endpoints'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const showSelector = ref(false)
const searchKeyword = ref('')
const experiments = ref<ExperimentItem[]>([])
const currentExperiment = ref<ExperimentItem | null>(null)
const instance = ref<ExperimentInstanceItem | null>(null)
const formParams = ref<Record<string, any>>({})

const reportDialogVisible = ref(false)
const savingReport = ref(false)
const submittingReport = ref(false)
const reportForm = ref({ content: '' })

const filteredExperiments = computed(() => {
  if (!searchKeyword.value) return experiments.value
  const kw = searchKeyword.value.toLowerCase()
  return experiments.value.filter(e => e.title.toLowerCase().includes(kw) || e.description?.toLowerCase().includes(kw))
})

const statusTagType = computed(() => {
  const m: Record<string, any> = { NOT_STARTED: 'info', RUNNING: 'success', PAUSED: 'warning', COMPLETED: '', ERROR: 'danger' }
  return m[instance.value?.status || 'NOT_STARTED'] || 'info'
})
const statusLabel = computed(() => {
  const m: Record<string, string> = { NOT_STARTED: '未开始', RUNNING: '进行中', PAUSED: '已暂停', COMPLETED: '已完成', ERROR: '异常' }
  return m[instance.value?.status || 'NOT_STARTED']
})
const instanceStatusType = computed(() => statusTagType.value)
const instanceStatusLabel = computed(() => statusLabel.value)

const renderedGuide = computed(() => {
  if (!currentExperiment.value?.guideContent) return '<p>暂无实验指导</p>'
  return currentExperiment.value.guideContent.replace(/\n/g, '<br>')
})

function parseOptions(options: string) {
  try { return JSON.parse(options || '[]') } catch { return [] }
}

function formatTime(seconds: number) {
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${m}分${s}秒`
}

async function loadExperiments() {
  loading.value = true
  try {
    const res = await labApi.list({ labType: 'ZERO_CODE', page: 1, pageSize: 50 })
    const data = (res as any)?.items || res
    experiments.value = data
  } catch (e) {
    console.error('加载实验失败:', e)
  } finally {
    loading.value = false
  }
}

async function startExperiment(exp: ExperimentItem) {
  currentExperiment.value = exp
  // 初始化参数默认值
  const params: Record<string, any> = {}
  exp.params?.forEach(p => {
    params[p.paramKey] = p.defaultValue || (p.paramType === 'TOGGLE' ? false : p.paramType === 'SLIDER' ? Number(p.defaultValue || p.minValue || 0) : '')
  })
  formParams.value = { ...params }

  try {
    const courseId = Number(route.query.courseId) || 1
    const res = await labApi.startExperiment(exp.id, { courseId, params })
    instance.value = res as any
    showSelector.value = false
    ElMessage.success('实验环境已启动')
  } catch (e: any) {
    ElMessage.error(e?.message || '启动实验失败')
  }
}

async function pauseInstance() {
  if (!instance.value) return
  try {
    await labApi.pauseInstance(instance.value.id)
    instance.value.status = 'PAUSED'
    ElMessage.success('实验已暂停')
  } catch (e: any) {
    ElMessage.error(e?.message || '暂停失败')
  }
}

async function resumeInstance() {
  if (!instance.value) return
  try {
    const res = await labApi.resumeInstance(instance.value.id)
    instance.value = res as any
    ElMessage.success('实验已恢复')
  } catch (e: any) {
    ElMessage.error(e?.message || '恢复失败')
  }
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

async function applyParams() {
  ElMessage.success('参数已应用（实际场景会触发后端推理）')
}

function openReport() {
  reportForm.value.content = ''
  reportDialogVisible.value = true
}

async function saveReport() {
  if (!instance.value) return
  savingReport.value = true
  try {
    await labApi.saveReport(instance.value.id, { content: reportForm.value.content })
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
    await labApi.saveReport(instance.value.id, { content: reportForm.value.content })
    await labApi.submitReport(instance.value.id)
    ElMessage.success('报告已提交')
    reportDialogVisible.value = false
  } catch (e: any) {
    ElMessage.error(e?.message || '提交失败')
  } finally {
    submittingReport.value = false
  }
}

function retryExperiment() {
  const exp = currentExperiment.value
  instance.value = null
  if (exp) startExperiment(exp)
}

onMounted(async () => {
  await loadExperiments()
  // 自动加载课程相关实验
  const courseId = route.query.courseId
  if (courseId) {
    showSelector.value = true
  }
})
</script>

<style scoped>
.zero-code-lab { height: calc(100vh - 60px); display: flex; flex-direction: column; background: var(--el-bg-color); }

.lab-header { padding: 12px 20px; background: var(--el-bg-color); border-bottom: 1px solid var(--el-border-color-light); }

.lab-body { flex: 1; display: flex; overflow: hidden; }

.lab-left { width: 45%; border-right: 1px solid var(--el-border-color-light); overflow: hidden; }
.guide-panel { height: 100%; display: flex; flex-direction: column; }
.guide-header { display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; border-bottom: 1px solid var(--el-border-color-light); background: var(--el-fill-color-light); }
.guide-header h3 { margin: 0; font-size: 15px; display: flex; align-items: center; gap: 6px; }
.guide-content { flex: 1; padding: 16px 20px; overflow-y: auto; font-size: 14px; line-height: 1.8; }

.lab-right { flex: 1; overflow-y: auto; padding: 16px; }

.lab-start { height: 100%; display: flex; align-items: center; justify-content: center; }

.experiment-selector { padding: 8px; }
.experiment-selector h4 { margin: 0 0 12px; }
.search-input { margin-bottom: 12px; }
.exp-card { padding: 12px 14px; border: 1px solid var(--el-border-color-lighter); border-radius: 8px; margin-bottom: 8px; cursor: pointer; transition: all 0.2s; }
.exp-card:hover { border-color: var(--el-color-primary); background: var(--el-color-primary-light-9); }
.exp-card-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.exp-title { font-weight: 600; font-size: 14px; }
.exp-meta { display: flex; gap: 16px; font-size: 12px; color: var(--el-text-color-secondary); margin-bottom: 4px; }
.exp-meta span { display: flex; align-items: center; gap: 2px; }
.exp-desc { font-size: 13px; color: var(--el-text-color-regular); margin: 0; }

.experiment-active { }
.status-bar { display: flex; justify-content: space-between; align-items: center; padding: 10px 14px; background: var(--el-fill-color-light); border-radius: 8px; margin-bottom: 16px; }
.status-info { display: flex; align-items: center; gap: 12px; }
.time-used { display: flex; align-items: center; gap: 4px; font-size: 13px; color: var(--el-text-color-secondary); }
.status-actions { display: flex; gap: 6px; }

.params-panel { background: var(--el-bg-color); border: 1px solid var(--el-border-color-lighter); border-radius: 8px; padding: 14px; margin-bottom: 16px; }
.params-panel h5 { margin: 0 0 12px; font-size: 14px; display: flex; align-items: center; gap: 4px; }
.param-item { margin-bottom: 14px; }
.param-item label { display: block; font-size: 13px; margin-bottom: 4px; color: var(--el-text-color-regular); }
.param-hint { font-size: 12px; color: var(--el-text-color-secondary); }
.param-control { margin-top: 4px; }
.apply-btn { margin-top: 8px; }

.result-panel { background: var(--el-bg-color); border: 1px solid var(--el-border-color-lighter); border-radius: 8px; padding: 14px; }
.result-panel h5 { margin: 0 0 12px; font-size: 14px; display: flex; align-items: center; gap: 4px; }
.result-placeholder { }
.result-actions { margin-top: 10px; display: flex; gap: 8px; }

.env-info { margin-top: 16px; }

.markdown-body :deep(a) { color: var(--el-color-primary); }
.markdown-body :deep(code) { background: var(--el-fill-color); padding: 2px 6px; border-radius: 4px; font-size: 13px; }
.markdown-body :deep(pre) { background: var(--el-fill-color); padding: 12px; border-radius: 6px; overflow-x: auto; }
</style>
