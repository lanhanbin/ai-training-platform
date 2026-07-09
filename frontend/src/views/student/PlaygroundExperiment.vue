<template>
  <div class="playground-experiment">
    <!-- 顶部栏 -->
    <div class="pg-topbar">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/student/dashboard' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: '/student/courses' }">课程中心</el-breadcrumb-item>
        <el-breadcrumb-item>P13 游乐场实验</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="pg-topbar-right">
        <span v-if="trainingState.isRunning" class="training-badge">
          <el-icon class="is-loading"><Loading /></el-icon>
          训练中 Epoch {{ trainingState.epoch }}/{{ config.epochs }}
        </span>
        <el-tag :type="accuracyTagType" size="small" v-if="bestTestAcc > 0">
          最佳准确率 {{ (bestTestAcc * 100).toFixed(1) }}%
        </el-tag>
      </div>
    </div>

    <!-- 主体：左文右境 -->
    <div class="pg-body">
      <!-- 左侧：实验指导书 -->
      <div class="pg-left">
        <ExperimentGuide
          title="P13 游乐场实验"
          :content="guideContent"
          :progress="guideProgress"
          :current-step="currentGuideStep"
          :completed-steps="completedGuideSteps"
          @step-change="onStepChange"
        />
      </div>

      <!-- 右侧：操作区 -->
      <div class="pg-right">
        <!-- Tab 切换：实验操作 | 实验报告 -->
        <el-tabs v-model="activeTab" class="pg-tabs">
          <el-tab-pane label="实验操作" name="play">
            <!-- 参数区域 -->
            <div class="pg-config">
              <!-- 数据集选择 -->
              <div class="config-group">
                <span class="config-label">数据集</span>
                <el-radio-group v-model="selectedDataset" size="small" @change="onDatasetChange">
                  <el-radio-button v-for="ds in DATASETS" :key="ds.id" :value="ds.id">
                    {{ ds.name }}
                  </el-radio-button>
                </el-radio-group>
              </div>

              <!-- 特征选择 -->
              <div class="config-group">
                <span class="config-label">特征</span>
                <el-checkbox-group v-model="enabledFeatureKeys" size="small" @change="onFeaturesChange">
                  <el-checkbox-button v-for="feat in ALL_FEATURES" :key="feat.key" :value="feat.key">
                    {{ feat.label }}
                  </el-checkbox-button>
                </el-checkbox-group>
              </div>

              <!-- 隐藏层配置 -->
              <div class="config-group">
                <span class="config-label">隐藏层</span>
                <div class="hidden-layer-config">
                  <div v-for="(layer, idx) in config.hiddenLayers" :key="idx" class="layer-row">
                    <span class="layer-label">层 {{ idx + 1 }}:</span>
                    <el-slider
                      :model-value="layer"
                      :min="0"
                      :max="8"
                      :step="2"
                      :marks="neuronMarks"
                      show-input
                      size="small"
                      style="width: 140px"
                      @update:model-value="(val: number) => updateHiddenLayer(idx, val)"
                    />
                  </div>
                  <el-button
                    size="small"
                    :disabled="config.hiddenLayers.length >= 3"
                    @click="addHiddenLayer"
                    text
                    type="primary"
                  >
                    + 添加隐藏层
                  </el-button>
                  <el-button
                    v-if="config.hiddenLayers.length > 0"
                    size="small"
                    text
                    type="danger"
                    @click="removeHiddenLayer"
                  >
                    移除最后一层
                  </el-button>
                </div>
              </div>

              <!-- 激活函数 -->
              <div class="config-group">
                <span class="config-label">激活函数</span>
                <el-radio-group v-model="config.activation" size="small" @change="onConfigChange">
                  <el-radio-button
                    v-for="act in NNEngine.ACTIVATIONS"
                    :key="act.value"
                    :value="act.value"
                  >
                    {{ act.label }}
                  </el-radio-button>
                </el-radio-group>
              </div>

              <!-- 学习率 -->
              <div class="config-group">
                <span class="config-label">学习率: <b>{{ config.learningRate.toFixed(3) }}</b></span>
                <el-slider
                  v-model="config.learningRate"
                  :min="0.001"
                  :max="0.5"
                  :step="0.001"
                  show-input
                  size="small"
                  style="width: 250px"
                  @change="onConfigChange"
                />
              </div>

              <!-- 正则化 -->
              <div class="config-group">
                <span class="config-label">L2 正则化: <b>{{ config.regularization.toFixed(3) }}</b></span>
                <el-slider
                  v-model="config.regularization"
                  :min="0"
                  :max="0.1"
                  :step="0.001"
                  show-input
                  size="small"
                  style="width: 250px"
                  @change="onConfigChange"
                />
              </div>
            </div>

            <!-- 决策边界可视化 -->
            <div class="pg-viz">
              <canvas ref="vizCanvas" class="viz-canvas" @click="onCanvasClick"></canvas>
              <div v-if="!hasTrained && !trainingState.isRunning" class="viz-overlay">
                <p>调整参数后点击「开始训练」</p>
                <p class="viz-hint">观察神经网络如何学习决策边界</p>
              </div>
            </div>

            <!-- 训练控制 + 统计 -->
            <div class="pg-controls">
              <div class="ctrl-buttons">
                <el-button
                  type="primary"
                  :icon="trainingState.isRunning ? VideoPause : VideoPlay"
                  @click="trainingState.isRunning ? pauseTraining() : startTraining()"
                  :disabled="enabledFeatureKeys.length === 0"
                >
                  {{ trainingState.isRunning ? '⏸ 暂停' : '▶ 开始训练' }}
                </el-button>
                <el-button @click="resetTraining" :disabled="trainingState.isRunning">
                  ⏹ 重置
                </el-button>
                <el-button @click="saveSnapshot" :disabled="!hasTrained" text>
                  💾 保存配置快照
                </el-button>
                <span class="ctrl-epoch-info" v-if="hasTrained">
                  训练: {{ (trainAcc * 100).toFixed(1) }}% | 测试: {{ (testAcc * 100).toFixed(1) }}%
                </span>
              </div>

              <!-- 损失曲线 -->
              <div class="loss-curve-container">
                <canvas ref="lossCanvas" class="loss-canvas"></canvas>
                <div v-if="lossOverfitWarning" class="overfit-warning">
                  ⚠️ 测试 Loss 开始上升，可能出现过拟合
                </div>
              </div>
            </div>

            <!-- 网络结构可视化 -->
            <div class="pg-network" v-if="networkSVG">
              <h4>网络结构</h4>
              <div class="network-svg" v-html="networkSVG"></div>
            </div>
          </el-tab-pane>

          <!-- 实验报告 Tab -->
          <el-tab-pane label="📋 实验报告" name="report">
            <ReportEditor
              ref="reportEditorRef"
              :template="reportTemplateConfig"
              :storage-key="'p13-playground-report'"
            />
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <!-- 配置快照对话框 -->
    <el-dialog v-model="showSnapshots" title="配置快照" width="750px">
      <el-empty v-if="snapshots.length === 0" description="暂无快照，训练完成后点击「💾 保存配置快照」" />
      <el-table v-else :data="snapshots" size="small" max-height="400">
        <el-table-column prop="name" label="名称" width="100" />
        <el-table-column prop="dataset" label="数据集" width="80" />
        <el-table-column label="特征" width="140">
          <template #default="{ row }">{{ row.features.join(', ') }}</template>
        </el-table-column>
        <el-table-column label="隐藏层" width="100">
          <template #default="{ row }">{{ row.hiddenLayers.length === 0 ? '无' : row.hiddenLayers.join(',') }}</template>
        </el-table-column>
        <el-table-column label="学习率" width="80">
          <template #default="{ row }">{{ row.learningRate.toFixed(3) }}</template>
        </el-table-column>
        <el-table-column label="激活函数" width="80">
          <template #default="{ row }">{{ row.activation }}</template>
        </el-table-column>
        <el-table-column label="训练准确率" width="90">
          <template #default="{ row }">{{ (row.trainAcc * 100).toFixed(1) }}%</template>
        </el-table-column>
        <el-table-column label="测试准确率" width="90">
          <template #default="{ row }">{{ (row.testAcc * 100).toFixed(1) }}%</template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row, $index }">
            <el-button size="small" text @click="loadSnapshot($index)">加载</el-button>
            <el-button size="small" text type="danger" @click="snapshots.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer v-if="snapshots.length > 0">
        <el-button @click="exportSnapshots">导出快照数据</el-button>
        <el-button type="primary" @click="showSnapshots = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { VideoPlay, VideoPause, Loading } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { NNEngine, type NNConfig, type TrainingState, type PredictionGrid } from '@/utils/tfjs/nn-engine'
import { DATASETS, ALL_FEATURES, type DataPoint, type FeatureSet, extractFeatures, normalizeFeatures } from '@/utils/tfjs/datasets'
import { renderDecisionBoundary, renderNetworkSVG } from '@/utils/tfjs/renderer'
import ExperimentGuide from '@/components/experiment/ExperimentGuide.vue'
import ReportEditor, { type ReportTemplate } from '@/components/experiment/ReportEditor.vue'

// ============ 引擎实例 ============
const engine = new NNEngine()

// ============ Refs ============
const vizCanvas = ref<HTMLCanvasElement>()
const lossCanvas = ref<HTMLCanvasElement>()
const reportEditorRef = ref()
const activeTab = ref('play')

// ============ 配置 ============
const selectedDataset = ref('binary')
const enabledFeatureKeys = ref<string[]>(['x1', 'x2'])
const config = reactive<NNConfig>(NNEngine.defaultConfig())

// 隐藏层 marks
const neuronMarks = { 0: '0', 2: '2', 4: '4', 6: '6', 8: '8' }

// ============ 训练状态 ============
const trainingState = reactive<TrainingState>({
  epoch: 0, totalEpochs: 0, trainLoss: 0, trainAcc: 0,
  testLoss: 0, testAcc: 0, isRunning: false, isPaused: false,
})
const hasTrained = ref(false)
const bestTestAcc = ref(0)
const trainAcc = ref(0)
const testAcc = ref(0)
const lossOverfitWarning = ref(false)

// ============ 数据 ============
const currentData = ref<DataPoint[]>([])
const predictionGrid = ref<PredictionGrid | null>(null)
const networkSVG = ref('')
const trainLossHistory = ref<number[]>([])
const testLossHistory = ref<number[]>([])

// ============ 快照 ============
interface Snapshot {
  name: string
  dataset: string
  features: string[]
  hiddenLayers: number[]
  learningRate: number
  activation: NNConfig['activation']
  regularization: number
  trainAcc: number
  testAcc: number
  config: NNConfig
}
const snapshots = ref<Snapshot[]>([])
const showSnapshots = ref(false)

// ============ 实验指导书 ============
const currentGuideStep = ref(0)
const completedGuideSteps = ref<Set<number>>(new Set())

const guideContent = computed(() => `# P13 游乐场实验 —— 神经网络可视化

> 不用写代码，直观理解神经网络的工作原理

---

## 📖 步骤 1：认识界面（0-10分钟）

欢迎来到神经网络游乐场！在右侧操作区你可以看到：

- **数据集选择器**：4种预设数据集（二分类/同心圆/螺旋形/异或）
- **特征勾选框**：选择哪些特征作为神经网络的输入
- **隐藏层配置器**：可以添加/移除隐藏层，调整每层神经元数量
- **学习率滑块**：控制模型每次更新的步长
- **激活函数选择**：ReLU/Sigmoid/Tanh/线性
- **决策边界画布**：蓝色区域 = 模型预测为 0，橙色区域 = 预测为 1
- **损失曲线**：观察训练过程中 Loss 的下降趋势

坐标系中蓝色圆点（类别 0）和橙色三角（类别 1）就是训练数据。

---

## 🔬 实验 1：初次训练（10-25分钟）

保持默认配置：
- 数据集：**二分类**
- 特征：**X₁, X₂**
- 隐藏层：**无**
- 学习率：**0.03**
- 激活函数：**Tanh**

点击 **▶ 开始训练**，观察决策边界的变化。

> 💡 **思考**：为什么没有隐藏层时，决策边界是一条直线？准确率能达到多少？

---

## 🔬 实验 2：添加隐藏层（25-45分钟）

在隐藏层配置器中添加 1~2 个隐藏层，每层设置 4~8 个神经元。

观察：
1. 决策边界开始**弯曲**，能够更好地分类
2. 损失曲线下降更快
3. 但层数太多时，测试 Loss 可能开始上升 → **过拟合！**

> ⚠️ 当你看到 "⚠️ 测试 Loss 开始上升" 警告时，说明模型记住了训练数据的噪声，泛化能力下降。

---

## 🔬 实验 3：调节学习率（45-60分钟）

保持 2 层隐藏层（6, 4 个神经元），分别尝试：

| 学习率 | 预期现象 |
|--------|---------|
| 0.001 | 训练很慢，Loss 下降缓慢 |
| 0.03  | 稳定收敛，效果较好 |
| 0.5   | Loss 剧烈震荡，难以收敛 |

> 💡 **思考**：学习率太大像什么？太小像什么？哪个值最合适？

---

## 🔬 实验 4：特征工程（60-80分钟）

切换到**螺旋形**数据集。

尝试只使用 X₁, X₂ → 无论怎么调隐藏层都很难分类！

然后**勾选 X₁², X₂², X₁·X₂** 等派生特征 → 观察决策边界的质变。

> 💡 **核心认知**：好特征比复杂模型更重要！这就是"特征工程"的力量。

---

## 📋 完成实验报告（80-90分钟）

切换到「📋 实验报告」标签页，记录你的 4 组实验配置和结果，回答思考题。

提交后系统会自动评分。`)

const guideProgress = computed(() => {
  if (snapshots.value.length >= 4) return 100
  return Math.round((snapshots.value.length / 4) * 100)
})

// ============ Computed ============
const accuracyTagType = computed(() => {
  if (bestTestAcc.value >= 0.9) return 'success'
  if (bestTestAcc.value >= 0.7) return 'warning'
  return 'danger'
})

// ============ Methods ============

function onStepChange(idx: number) {
  currentGuideStep.value = idx
}

function onDatasetChange() {
  resetTraining()
  currentData.value = DATASETS.find(d => d.id === selectedDataset.value)?.generate() || []
  renderViz()
}

function onFeaturesChange() {
  if (enabledFeatureKeys.value.length === 0) {
    ElMessage.warning('请至少选择一个特征')
    enabledFeatureKeys.value = ['x1']
  }
  resetTraining()
}

function onConfigChange() {
  // 参数变化时不需要重置，但需要重新构建模型
}

function addHiddenLayer() {
  config.hiddenLayers = [...config.hiddenLayers, 4]
  resetTraining()
}

function removeHiddenLayer() {
  config.hiddenLayers = config.hiddenLayers.slice(0, -1)
  resetTraining()
}

function updateHiddenLayer(idx: number, val: number) {
  const newLayers = [...config.hiddenLayers]
  newLayers[idx] = val
  config.hiddenLayers = newLayers
  resetTraining()
}

// ============ 训练 ============
async function startTraining() {
  if (enabledFeatureKeys.value.length === 0) {
    ElMessage.warning('请至少选择一个特征')
    return
  }

  // 准备数据
  const features = ALL_FEATURES.map(f => ({
    ...f,
    enabled: enabledFeatureKeys.value.includes(f.key),
  }))

  const allPoints = currentData.value
  const { normalized, labels } = normalizeFeatures(allPoints, features)

  // 划分训练/测试集
  const splitIdx = Math.floor(normalized.length * (1 - config.testSplit))
  const trainX = normalized.slice(0, splitIdx)
  const trainY = labels.slice(0, splitIdx)
  const testX = normalized.slice(splitIdx)
  const testY = labels.slice(splitIdx)

  // 构建模型
  const inputDim = features.filter(f => f.enabled).length
  engine.buildModel({ ...config, inputDim })
  engine.loadData(trainX, trainY, testX, testY)

  // 重置历史
  trainLossHistory.value = []
  testLossHistory.value = []
  lossOverfitWarning.value = false

  trainingState.isRunning = true
  trainingState.isPaused = false

  try {
    await engine.train(config.epochs, config.batchSize, (state) => {
      Object.assign(trainingState, state)
      trainAcc.value = state.trainAcc
      testAcc.value = state.testAcc
      if (state.testAcc > bestTestAcc.value) bestTestAcc.value = state.testAcc

      // 记录损失历史
      trainLossHistory.value.push(state.trainLoss)
      testLossHistory.value.push(state.testLoss)

      // 每 5 轮更新决策边界
      if (state.epoch % 5 === 0 || state.epoch === 1) {
        updatePredictionGrid(features)
        updateNetworkSVG()
        renderLossCurve()
        renderViz()
      }

      // 检测过拟合
      if (testLossHistory.value.length > 20) {
        const recent = testLossHistory.value.slice(-10)
        const first = testLossHistory.value.slice(-20, -10)
        const recentAvg = recent.reduce((a, b) => a + b, 0) / recent.length
        const firstAvg = first.reduce((a, b) => a + b, 0) / first.length
        lossOverfitWarning.value = recentAvg > firstAvg * 1.1 && state.trainLoss < recentAvg * 0.5
      }
    })
  } catch (e: any) {
    if (e.message !== 'aborted') ElMessage.error('训练出错: ' + e.message)
  }

  trainingState.isRunning = false
  hasTrained.value = true

  // 最终更新
  await updatePredictionGrid(features)
  updateNetworkSVG()
  renderLossCurve()
  renderViz()

  // 自动标记完成步骤
  const completed = completedGuideSteps.value
  if (snapshots.value.length === 0) completed.add(0)
  completedGuideSteps.value = new Set(completed)

  ElMessage.success(`训练完成！最佳测试准确率: ${(bestTestAcc.value * 100).toFixed(1)}%`)
}

function pauseTraining() {
  engine.pause()
  trainingState.isRunning = false
  trainingState.isPaused = true
  ElMessage.info('训练已暂停')
}

function resetTraining() {
  engine.dispose()
  predictionGrid.value = null
  networkSVG.value = ''
  trainLossHistory.value = []
  testLossHistory.value = []
  lossOverfitWarning.value = false
  hasTrained.value = false
  trainAcc.value = 0
  testAcc.value = 0
  Object.assign(trainingState, {
    epoch: 0, totalEpochs: 0, trainLoss: 0, trainAcc: 0,
    testLoss: 0, testAcc: 0, isRunning: false, isPaused: false,
  })
  renderViz()
}

async function updatePredictionGrid(features: { key: string; enabled: boolean }[]) {
  try {
    const grid = await engine.predictGrid(-6, 6, -6, 6, 200, 200, features)
    predictionGrid.value = grid
  } catch {
    predictionGrid.value = null
  }
}

function updateNetworkSVG() {
  const features = ALL_FEATURES.filter(f => enabledFeatureKeys.value.includes(f.key))
  const weights = engine.getWeights()
  networkSVG.value = renderNetworkSVG(
    features.length,
    config.hiddenLayers.filter(n => n > 0),
    1,
    weights,
  )
}

// ============ 可视化 ============
function renderViz() {
  const canvas = vizCanvas.value
  if (!canvas) return

  const dpr = window.devicePixelRatio || 1
  const rect = canvas.getBoundingClientRect()
  canvas.width = rect.width * dpr
  canvas.height = rect.height * dpr

  const ctx = canvas.getContext('2d')
  if (!ctx) return

  ctx.scale(dpr, dpr)

  renderDecisionBoundary(ctx, canvas, predictionGrid.value, currentData.value, {
    xMin: -6, xMax: 6, yMin: -6, yMax: 6,
    pointRadius: rect.width > 500 ? 4 : 3,
  })
}

function renderLossCurve() {
  const canvas = lossCanvas.value
  if (!canvas) return

  const dpr = window.devicePixelRatio || 1
  const rect = canvas.getBoundingClientRect()
  canvas.width = rect.width * dpr
  canvas.height = rect.height * dpr

  const ctx = canvas.getContext('2d')
  if (!ctx) return

  ctx.scale(dpr, dpr)

  const w = rect.width
  const h = rect.height
  const pad = { l: 45, r: 10, t: 15, b: 25 }
  const pw = w - pad.l - pad.r
  const ph = h - pad.t - pad.b

  ctx.clearRect(0, 0, w, h)

  // 背景
  ctx.fillStyle = '#fafbfc'
  ctx.fillRect(0, 0, w, h)

  // Y 轴标签
  ctx.fillStyle = '#909399'
  ctx.font = '10px sans-serif'
  ctx.textAlign = 'right'
  for (let i = 0; i <= 4; i++) {
    const y = pad.t + (ph * i) / 4
    ctx.fillText((1 - i / 4).toFixed(2), pad.l - 6, y + 4)
  }

  // X 轴标签
  ctx.textAlign = 'center'
  const histLen = trainLossHistory.value.length
  if (histLen > 1) {
    for (let i = 0; i <= 4; i++) {
      const epoch = Math.round((histLen * i) / 4) || 1
      const x = pad.l + (pw * i) / 4
      ctx.fillText(String(epoch), x, h - 8)
    }
  }

  ctx.font = '11px sans-serif'
  ctx.fillStyle = '#303133'
  ctx.textAlign = 'center'
  ctx.fillText('训练 Loss（蓝实线）vs 测试 Loss（橙虚线）', w / 2, pad.t - 4)

  // 绘制曲线
  if (histLen > 1) {
    // 训练 Loss（蓝色实线）
    ctx.beginPath()
    ctx.strokeStyle = '#409eff'
    ctx.lineWidth = 1.5
    for (let i = 0; i < histLen; i++) {
      const x = pad.l + (pw * i) / (histLen - 1)
      const y = pad.t + ph * (1 - Math.min(trainLossHistory.value[i], 1))
      if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y)
    }
    ctx.stroke()

    // 测试 Loss（橙色虚线）
    if (testLossHistory.value.length > 1) {
      ctx.beginPath()
      ctx.setLineDash([4, 3])
      ctx.strokeStyle = '#e6a23c'
      ctx.lineWidth = 1.5
      for (let i = 0; i < testLossHistory.value.length; i++) {
        const x = pad.l + (pw * i) / (testLossHistory.value.length - 1)
        const y = pad.t + ph * (1 - Math.min(testLossHistory.value[i], 1))
        if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y)
      }
      ctx.stroke()
      ctx.setLineDash([])
    }
  }
}

// ============ 快照管理 ============
function saveSnapshot() {
  const ds = DATASETS.find(d => d.id === selectedDataset.value)
  const features = ALL_FEATURES.filter(f => enabledFeatureKeys.value.includes(f.key))

  snapshots.value.push({
    name: `快照 ${snapshots.value.length + 1}`,
    dataset: ds?.name || selectedDataset.value,
    features: features.map(f => f.label),
    hiddenLayers: [...config.hiddenLayers],
    learningRate: config.learningRate,
    activation: config.activation,
    regularization: config.regularization,
    trainAcc: trainAcc.value,
    testAcc: testAcc.value,
    config: { ...config },
  })

  ElMessage.success('配置快照已保存！')

  // 标记指导书步骤完成
  const completed = completedGuideSteps.value
  const idx = snapshots.value.length - 1
  if (idx < 4) completed.add(idx)
  completedGuideSteps.value = new Set(completed)
}

function loadSnapshot(idx: number) {
  const s = snapshots.value[idx]
  selectedDataset.value = DATASETS.find(d => d.name === s.dataset)?.id || 'binary'
  enabledFeatureKeys.value = ALL_FEATURES
    .filter(f => s.features.includes(f.label))
    .map(f => f.key)
  config.hiddenLayers = [...s.hiddenLayers]
  config.learningRate = s.learningRate
  config.activation = s.activation
  config.regularization = s.regularization
  showSnapshots.value = false
  onDatasetChange()
  ElMessage.success(`已加载「${s.name}」配置`)
}

function exportSnapshots() {
  const blob = new Blob([JSON.stringify(snapshots.value, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'p13-playground-snapshots.json'
  a.click()
  URL.revokeObjectURL(url)
  ElMessage.success('快照数据已导出')
}

// ============ 实验报告模板 ============
const reportTemplateConfig: ReportTemplate = {
  titleLabel: '实验标题',
  showAbstract: false,
  sections: [
    { label: '实验配置记录表', key: 'config_table', placeholder: '请填写你的 4 组实验配置记录...' },
    { label: '思考题 Q1: 过拟合现象', key: 'q1', placeholder: '描述你在实验 2 中观察到的过拟合现象...' },
    { label: '思考题 Q2: 学习率影响', key: 'q2', placeholder: '分析不同学习率对训练过程的影响...' },
    { label: '思考题 Q3: 特征工程', key: 'q3', placeholder: '描述你通过特征组合提高螺旋形数据准确率的经验...' },
  ],
}

// Default report content template string — injected into the initial content
const reportTemplate = computed(() => `## P13 游乐场实验 — 实验报告

### 实验配置记录表

| 实验编号 | 数据集 | 特征 | 隐藏层结构 | 学习率 | 激活函数 | 训练准确率 | 测试准确率 |
|---------|--------|------|-----------|--------|---------|-----------|-----------|
| 实验 1 | ______ | X₁, X₂ | 无 | 0.03 | Tanh | __% | __% |
| 实验 2 | ______ | X₁, X₂ | ______ | 0.03 | Tanh | __% | __% |
| 实验 3 | ______ | X₁, X₂ | ______ | ______ | Tanh | __% | __% |
| 实验 4 | 螺旋形 | ______ | ______ | 0.03 | Tanh | __% | __% |

### 思考题

**Q1：在实验 2 中，你观察到过拟合现象了吗？请描述你看到的现象（决策边界和损失曲线的变化）。**

> 请在此作答...

**Q2：在实验 3 中，学习率分别为 0.001、0.03、0.5 时，训练过程有什么不同？哪个学习率效果最好？为什么？**

> 请在此作答...

**Q3：在实验 4 中，你是如何通过特征组合提高螺旋形数据分类准确率的？这让你对"特征工程"有什么理解？**

> 请在此作答...
`)

// ============ Canvas 点击 ============
function onCanvasClick(e: MouseEvent) {
  // 不做交互，仅用于未来扩展
}

// ============ Resize 处理 ============
let resizeObserver: ResizeObserver | null = null

onMounted(() => {
  currentData.value = DATASETS[0].generate()

  nextTick(() => {
    renderViz()
    renderLossCurve()

    if (vizCanvas.value) {
      resizeObserver = new ResizeObserver(() => {
        renderViz()
        renderLossCurve()
      })
      resizeObserver.observe(vizCanvas.value)
    }
  })
})

onUnmounted(() => {
  engine.dispose()
  resizeObserver?.disconnect()
})
</script>

<style scoped>
.playground-experiment {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 60px);
  background: #f0f2f5;
}

/* 顶部栏 */
.pg-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 20px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  flex-shrink: 0;
}

.pg-topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.training-badge {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #409eff;
  font-weight: 500;
}

/* 主体 */
.pg-body {
  display: flex;
  flex: 1;
  overflow: hidden;
}

/* 左侧指导书 */
.pg-left {
  width: 360px;
  flex-shrink: 0;
  border-right: 1px solid #e4e7ed;
  background: #fff;
  overflow: hidden;
}

/* 右侧操作区 */
.pg-right {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
  background: #f0f2f5;
}

.pg-tabs {
  height: 100%;
}

.pg-tabs :deep(.el-tabs__content) {
  height: calc(100% - 40px);
  overflow-y: auto;
}

.pg-tabs :deep(.el-tab-pane) {
  height: 100%;
}

/* 配置区域 */
.pg-config {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 16px;
  padding: 12px;
  background: #fff;
  border-radius: 8px;
  margin-bottom: 10px;
}

.config-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.config-label {
  font-size: 13px;
  color: #606266;
  white-space: nowrap;
  min-width: 60px;
}

.config-label b {
  color: #409eff;
}

.hidden-layer-config {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.layer-row {
  display: flex;
  align-items: center;
  gap: 4px;
}

.layer-label {
  font-size: 12px;
  color: #909399;
  min-width: 30px;
}

/* 可视化画布 */
.pg-viz {
  position: relative;
  aspect-ratio: 1;
  max-height: 420px;
  margin-bottom: 10px;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #e4e7ed;
}

.viz-canvas {
  width: 100%;
  height: 100%;
  cursor: crosshair;
}

.viz-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.85);
  pointer-events: none;
}

.viz-overlay p {
  color: #909399;
  font-size: 15px;
  margin: 4px;
}

.viz-hint {
  font-size: 13px !important;
  color: #c0c4cc !important;
}

/* 训练控制 */
.pg-controls {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  padding: 12px;
  background: #fff;
  border-radius: 8px;
  margin-bottom: 10px;
}

.ctrl-buttons {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.ctrl-epoch-info {
  font-size: 13px;
  color: #606266;
  margin-left: 8px;
}

.loss-curve-container {
  flex: 1;
  position: relative;
}

.loss-canvas {
  width: 100%;
  height: 130px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
}

.overfit-warning {
  position: absolute;
  top: 4px;
  right: 8px;
  background: #fef0f0;
  border: 1px solid #fde2e2;
  color: #f56c6c;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}

/* 网络结构 */
.pg-network {
  padding: 12px;
  background: #fff;
  border-radius: 8px;
  margin-bottom: 10px;
}

.pg-network h4 {
  margin: 0 0 10px;
  font-size: 14px;
  color: #303133;
}

.network-svg {
  text-align: center;
}

.network-svg :deep(svg) {
  max-width: 100%;
  max-height: 250px;
}
</style>
