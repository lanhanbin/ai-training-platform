<template>
  <div class="result-visualizer">
    <!-- 加载中 -->
    <div v-if="loading" class="viz-loading">
      <el-icon class="is-loading" :size="28"><Loading /></el-icon>
      <p>{{ loadingText || '正在生成结果...' }}</p>
    </div>

    <!-- 错误 -->
    <div v-else-if="error" class="viz-error">
      <el-result icon="error" :title="error" sub-title="请检查参数后重试">
        <template #extra>
          <el-button type="primary" size="small" @click="$emit('retry')">重试</el-button>
        </template>
      </el-result>
    </div>

    <!-- 空数据 -->
    <div v-else-if="isEmpty" class="viz-empty">
      <el-empty :description="emptyText || '暂无结果数据'" :image-size="80">
        <template v-if="canRun" #default>
          <el-button type="primary" @click="$emit('run')">开始运行</el-button>
        </template>
      </el-empty>
    </div>

    <!-- 可视化内容 -->
    <div v-else class="viz-content">
      <!-- 训练曲线 -->
      <div v-if="charts.trainingCurve" class="viz-chart-card">
        <h4 class="chart-title">训练曲线</h4>
        <canvas :ref="el => setCanvasRef('trainingCurve', el as HTMLCanvasElement)"></canvas>
      </div>

      <!-- 通用图表 -->
      <div v-if="charts.generic && charts.generic.length > 0" class="viz-charts">
        <div v-for="(chart, idx) in charts.generic" :key="idx" class="viz-chart-card">
          <h4 class="chart-title">{{ chart.title || `图表 ${idx + 1}` }}</h4>
          <canvas :ref="el => setCanvasRef(`generic_${idx}`, el as HTMLCanvasElement)"></canvas>
        </div>
      </div>

      <!-- 热力图 -->
      <div v-if="heatmap" class="viz-chart-card">
        <h4 class="chart-title">{{ heatmap.title || '热力图' }}</h4>
        <canvas :ref="el => setCanvasRef('heatmap', el as HTMLCanvasElement)"></canvas>
      </div>

      <!-- 混淆矩阵 -->
      <div v-if="confusionMatrix" class="viz-chart-card">
        <h4 class="chart-title">{{ confusionMatrix.title || '混淆矩阵' }}</h4>
        <div class="confusion-matrix" :style="{ gridTemplateColumns: `repeat(${confusionMatrix.labels.length + 1}, auto)` }">
          <div class="cm-cell cm-header"></div>
          <div v-for="label in confusionMatrix.labels" :key="'h_' + label" class="cm-cell cm-header">
            {{ label }}
          </div>
          <template v-for="(row, ri) in confusionMatrix.matrix" :key="'r_' + ri">
            <div class="cm-cell cm-header">{{ confusionMatrix.labels[ri] }}</div>
            <div
              v-for="(val, ci) in row"
              :key="'c_' + ri + '_' + ci"
              class="cm-cell"
              :style="getCmStyle(val, confusionMatrix.matrix)"
              :title="`${confusionMatrix.labels[ri]}→${confusionMatrix.labels[ci]}: ${val}`"
            >
              {{ val }}
            </div>
          </template>
        </div>
      </div>

      <!-- 图片结果 -->
      <div v-if="images && images.length > 0" class="viz-images">
        <div v-for="(img, idx) in images" :key="idx" class="viz-image-card">
          <img :src="img.src" :alt="img.label || '结果图'" />
          <p v-if="img.label">{{ img.label }}</p>
        </div>
      </div>

      <!-- 文本/表格结果 -->
      <div v-if="textResults && textResults.length > 0" class="viz-texts">
        <div v-for="(tr, idx) in textResults" :key="idx" class="viz-text-card">
          <h5>{{ tr.label }}</h5>
          <p>{{ tr.value }}</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { Chart, registerables } from 'chart.js'

Chart.register(...registerables)

// ============ Types ============
export interface ChartConfig {
  title?: string
  type: 'line' | 'bar' | 'pie' | 'doughnut' | 'scatter'
  labels: string[]
  datasets: Array<{
    label: string
    data: number[]
    borderColor?: string
    backgroundColor?: string | string[]
    fill?: boolean
  }>
  options?: Record<string, any>
}

export interface HeatmapConfig {
  title?: string
  xLabels: string[]
  yLabels: string[]
  data: number[][]
  colorScale?: string[]
}

export interface ConfusionMatrixConfig {
  title?: string
  labels: string[]
  matrix: number[][]
}

export interface ImageResult {
  src: string
  label?: string
}

export interface TextResult {
  label: string
  value: string | number
}

export interface TrainingCurveData {
  epochs: number[]
  loss?: number[]
  accuracy?: number[]
  valLoss?: number[]
  valAccuracy?: number[]
}

// ============ Props ============
const props = withDefaults(defineProps<{
  loading?: boolean
  loadingText?: string
  error?: string
  emptyText?: string
  canRun?: boolean

  trainingCurve?: TrainingCurveData | null
  charts?: {
    trainingCurve?: boolean
    generic?: ChartConfig[]
  }
  heatmap?: HeatmapConfig | null
  confusionMatrix?: ConfusionMatrixConfig | null
  images?: ImageResult[]
  textResults?: TextResult[]
}>(), {
  charts: () => ({ generic: [] }),
  images: () => [],
  textResults: () => [],
})

// ============ Emits ============
defineEmits<{
  retry: []
  run: []
}>()

// ============ State ============
const canvasRefs: Record<string, HTMLCanvasElement | null> = {}
const chartInstances: Record<string, Chart> = {}

function setCanvasRef(key: string, el: HTMLCanvasElement | null) {
  canvasRefs[key] = el
}

const isEmpty = ref(true)

// ============ Watch ============
watch(
  () => [props.trainingCurve, props.charts, props.heatmap, props.confusionMatrix, props.images, props.textResults],
  () => {
    const hasData =
      props.trainingCurve ||
      (props.charts?.generic && props.charts.generic.length > 0) ||
      props.heatmap ||
      props.confusionMatrix ||
      (props.images && props.images.length > 0) ||
      (props.textResults && props.textResults.length > 0)

    isEmpty.value = !hasData
    if (hasData) nextTick(() => renderCharts())
  },
  { deep: true, immediate: true }
)

// ============ Methods ============
function renderCharts() {
  // Destroy existing charts
  Object.values(chartInstances).forEach(c => c.destroy())
  Object.keys(chartInstances).forEach(k => delete chartInstances[k])

  // Training curve
  if (props.trainingCurve && canvasRefs['trainingCurve']) {
    const tc = props.trainingCurve
    const datasets: any[] = []
    const colors = ['#409eff', '#67c23a', '#e6a23c', '#f56c6c']

    if (tc.loss) datasets.push({
      label: 'Loss', data: tc.loss, borderColor: colors[3], backgroundColor: 'transparent', tension: 0.3, yAxisID: 'y',
    })
    if (tc.valLoss) datasets.push({
      label: 'Val Loss', data: tc.valLoss, borderColor: colors[3], backgroundColor: 'transparent', tension: 0.3, borderDash: [5, 3], yAxisID: 'y',
    })
    if (tc.accuracy) datasets.push({
      label: 'Accuracy', data: tc.accuracy, borderColor: colors[0], backgroundColor: 'transparent', tension: 0.3, yAxisID: 'y1',
    })
    if (tc.valAccuracy) datasets.push({
      label: 'Val Accuracy', data: tc.valAccuracy, borderColor: colors[0], backgroundColor: 'transparent', tension: 0.3, borderDash: [5, 3], yAxisID: 'y1',
    })

    chartInstances['trainingCurve'] = new Chart(canvasRefs['trainingCurve']!, {
      type: 'line',
      data: { labels: tc.epochs.map(String), datasets },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        interaction: { intersect: false, mode: 'index' },
        scales: {
          y: { type: 'linear', display: true, position: 'left', title: { display: true, text: 'Loss' } },
          y1: { type: 'linear', display: true, position: 'right', title: { display: true, text: 'Accuracy' }, grid: { drawOnChartArea: false }, min: 0, max: 1 },
        },
        plugins: { legend: { position: 'top' } },
      },
    })
  }

  // Generic charts
  if (props.charts?.generic) {
    props.charts.generic.forEach((chart, idx) => {
      const key = `generic_${idx}`
      if (!canvasRefs[key]) return

      chartInstances[key] = new Chart(canvasRefs[key]!, {
        type: chart.type,
        data: { labels: chart.labels, datasets: chart.datasets.map(d => ({ ...d })) },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          plugins: { legend: { position: 'top' } },
          ...chart.options,
        },
      })
    })
  }

  // Heatmap
  if (props.heatmap && canvasRefs['heatmap']) {
    renderHeatmap(props.heatmap, canvasRefs['heatmap']!)
  }
}

function renderHeatmap(config: HeatmapConfig, canvas: HTMLCanvasElement) {
  const ctx = canvas.getContext('2d')!
  const { xLabels, yLabels, data } = config

  const cellW = 50
  const cellH = 30
  const padL = 60
  const padT = 10

  canvas.width = padL + xLabels.length * cellW
  canvas.height = padT + yLabels.length * cellH

  const maxVal = Math.max(...data.flat(), 1)

  for (let y = 0; y < yLabels.length; y++) {
    for (let x = 0; x < xLabels.length; x++) {
      const val = data[y]?.[x] ?? 0
      const intensity = val / maxVal
      const r = Math.floor(255 * (1 - intensity))
      const g = Math.floor(255 * (1 - intensity))
      const b = 255
      ctx.fillStyle = `rgb(${r},${g},${b})`
      ctx.fillRect(padL + x * cellW, padT + y * cellH, cellW, cellH)
      ctx.strokeStyle = '#fff'
      ctx.strokeRect(padL + x * cellW, padT + y * cellH, cellW, cellH)
      ctx.fillStyle = intensity > 0.6 ? '#fff' : '#333'
      ctx.font = '11px sans-serif'
      ctx.textAlign = 'center'
      ctx.fillText(String(Math.round(val * 100) / 100), padL + x * cellW + cellW / 2, padT + y * cellH + cellH / 2 + 4)
    }
  }

  // Labels
  ctx.fillStyle = '#333'
  ctx.font = '11px sans-serif'
  ctx.textAlign = 'right'
  yLabels.forEach((label, i) => {
    ctx.fillText(label, padL - 6, padT + i * cellH + cellH / 2 + 4)
  })
  ctx.textAlign = 'center'
  xLabels.forEach((label, i) => {
    ctx.fillText(label, padL + i * cellW + cellW / 2, padT + yLabels.length * cellH + 16)
  })
}

function getCmStyle(val: number, matrix: number[][]) {
  const total = matrix.flat().reduce((a, b) => a + b, 1)
  const intensity = Math.min(val / Math.max(...matrix.flat(), 1), 1)
  const alpha = 0.15 + intensity * 0.85
  return { backgroundColor: `rgba(64, 158, 255, ${alpha})` }
}
</script>

<style scoped>
.result-visualizer {
  min-height: 200px;
}

.viz-loading,
.viz-error,
.viz-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 250px;
  color: #909399;
}

.viz-loading p { margin-top: 12px; font-size: 13px; }

.viz-content { padding: 8px 0; }

.viz-chart-card {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
}

.viz-charts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(400px, 1fr));
  gap: 16px;
}

.chart-title {
  margin: 0 0 12px 0;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.viz-chart-card canvas {
  max-height: 300px;
}

/* 混淆矩阵 */
.confusion-matrix {
  display: grid;
  gap: 1px;
  background: #ebeef5;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  overflow: hidden;
  font-size: 12px;
}

.cm-cell {
  padding: 6px 10px;
  text-align: center;
  background: #fff;
  min-width: 48px;
}

.cm-header {
  background: #f5f7fa;
  font-weight: 600;
  color: #303133;
}

/* 图片结果 */
.viz-images {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 12px;
  margin-top: 12px;
}

.viz-image-card {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  overflow: hidden;
}

.viz-image-card img {
  width: 100%;
  display: block;
}

.viz-image-card p {
  padding: 6px 10px;
  font-size: 12px;
  color: #909399;
  text-align: center;
  margin: 0;
}

/* 文本结果 */
.viz-texts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
  margin-top: 12px;
}

.viz-text-card {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 12px 16px;
  text-align: center;
}

.viz-text-card h5 {
  margin: 0 0 4px;
  font-size: 12px;
  color: #909399;
}

.viz-text-card p {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}
</style>
