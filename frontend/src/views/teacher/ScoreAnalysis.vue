<template>
  <div class="score-analysis">
    <h2>成绩分析与学情预警</h2>

    <!-- 课程筛选 -->
    <div class="toolbar">
      <el-select v-model="selectedCourseId" placeholder="选择课程" @change="loadAll">
        <el-option v-for="c in courses" :key="c.id" :label="c.title" :value="c.id" />
      </el-select>
      <el-button type="primary" @click="loadAll" :loading="loading" :disabled="!selectedCourseId">刷新数据</el-button>
    </div>

    <div v-if="selectedCourseId" class="content">
      <!-- 概览卡片 -->
      <div class="overview-row">
        <el-card class="ov-card">
          <div class="ov-num">{{ summary.studentCount }}</div>
          <div class="ov-label">参评学生</div>
        </el-card>
        <el-card class="ov-card">
          <div class="ov-num">{{ summary.mean }}</div>
          <div class="ov-label">平均分</div>
        </el-card>
        <el-card class="ov-card">
          <div class="ov-num">{{ summary.median }}</div>
          <div class="ov-label">中位数</div>
        </el-card>
        <el-card class="ov-card">
          <div class="ov-num">{{ summary.passRate }}%</div>
          <div class="ov-label">及格率</div>
        </el-card>
      </div>

      <div class="charts-row">
        <!-- 成绩分布 -->
        <el-card class="chart-card">
          <template #header><span>成绩分布</span></template>
          <div v-if="Object.keys(summary.distribution).length" class="distribution-bars">
            <div v-for="([range, count]) in sortedDistribution" :key="range" class="dist-bar-item">
              <span class="dist-label">{{ range }}</span>
              <div class="dist-bar-wrapper">
                <div class="dist-bar-fill" :style="{ width: barWidth(count, summary.studentCount), backgroundColor: barColor(range) }">
                  <span class="dist-count">{{ count }}</span>
                </div>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无数据" />
        </el-card>

        <!-- 知识点掌握度全景 -->
        <el-card class="chart-card">
          <template #header><span>知识点掌握度全景</span></template>
          <div v-if="kpSummary?.knowledgePoints?.length" class="kp-overview">
            <div v-for="kp in kpSummary.knowledgePoints.slice(0, 8)" :key="kp.kpId" class="kp-ov-item">
              <span class="kp-ov-name" :title="kp.kpName">{{ kp.kpName }}</span>
              <el-progress
                :percentage="kp.avgMastery"
                :stroke-width="10"
                :color="scoreColor(kp.avgMastery)"
              />
            </div>
          </div>
          <el-empty v-else description="暂无数据" />
        </el-card>
      </div>

      <!-- 总评排名表 -->
      <el-card class="rank-card">
        <template #header><span>总评排名</span></template>
        <el-table :data="finalGrades" stripe size="small" max-height="400">
          <el-table-column type="index" label="#" width="50" />
          <el-table-column prop="studentName" label="姓名" width="120" />
          <el-table-column prop="totalScore" label="总评" sortable :sort-method="(a:any,b:any)=>a-b" align="center" />
          <el-table-column prop="gradeLetter" label="等级" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="letterTag(row.gradeLetter)" size="small">{{ row.gradeLetter }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="rankInClass" label="排名" width="100" align="center">
            <template #default="{ row }">{{ row.rankInClass }} / {{ row.totalStudents }}</template>
          </el-table-column>
          <el-table-column prop="experimentAvg" label="实验平均" width="90" align="center" />
          <el-table-column prop="assignmentAvg" label="作业平均" width="90" align="center" />
          <el-table-column prop="examScore" label="考试" width="80" align="center">
            <template #default="{ row }">{{ row.examScore ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120" align="center">
            <template #default="{ row }">
              <el-button type="primary" link size="small" @click="viewDetail(row)">详情</el-button>
              <el-button type="warning" link size="small" @click="exportForStudent(row)">导出</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 学困生预警 -->
      <el-card class="alerts-card">
        <template #header>
          <div class="card-header-row">
            <span>学困生预警</span>
            <el-badge :value="alerts.filter(a=>!a.isResolved).length" type="danger">
              <el-button size="small" @click="generateAlerts">检测预警</el-button>
            </el-badge>
          </div>
        </template>
        <el-table :data="alerts" stripe size="small" max-height="300">
          <el-table-column prop="studentName" label="学生" width="120" />
          <el-table-column prop="alertType" label="预警类型" width="140">
            <template #default="{ row }">
              <el-tag :type="alertTag(row.alertLevel)" size="small">{{ alertLabel(row.alertType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="alertLevel" label="级别" width="90">
            <template #default="{ row }">
              <el-tag :type="alertTag(row.alertLevel)" size="small">{{ row.alertLevel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="产生时间" width="170">
            <template #default="{ row }">{{ row.createdAt?.slice(0, 16) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" align="center">
            <template #default="{ row }">
              <el-button v-if="!row.isResolved" type="success" link size="small" @click="resolveAlert(row.id)">处理</el-button>
              <el-tag v-else type="info" size="small">已处理</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!alerts.length" description="暂无预警" />
      </el-card>
    </div>

    <el-empty v-else description="请先选择课程" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { courseApi, evalApi, type GradeSummary, type FinalGrade, type LearningAlert } from '@/api/endpoints'

const courses = ref<any[]>([])
const selectedCourseId = ref<number | null>(null)
const loading = ref(false)

const summary = ref<GradeSummary>({ studentCount: 0, mean: 0, median: 0, passRate: 0, distribution: {} })
const finalGrades = ref<FinalGrade[]>([])
const alerts = ref<LearningAlert[]>([])
const kpSummary = ref<any>(null)

const sortedDistribution = computed(() => {
  const order = ['90-100', '80-89', '70-79', '60-69', '<60']
  return order
    .map(k => [k, summary.value.distribution[k] || 0] as [string, number])
    .filter(([, v]) => v > 0)
})

onMounted(async () => {
  const res = await courseApi.myCourses()
  courses.value = res.data?.items || []
  if (courses.value.length > 0) {
    selectedCourseId.value = courses.value[0].id
    loadAll()
  }
})

async function loadAll() {
  if (!selectedCourseId.value) return
  loading.value = true
  const cid = selectedCourseId.value

  try {
    const [sumRes, finalRes, alertRes, kpRes] = await Promise.all([
      evalApi.getGradeSummary(cid),
      evalApi.getFinalGrades(cid),
      evalApi.getAlerts({ courseId: cid, resolved: false }),
      evalApi.getCourseKnowledgeSummary(cid),
    ])

    summary.value = sumRes.data || { studentCount: 0, mean: 0, median: 0, passRate: 0, distribution: {} }
    finalGrades.value = finalRes.data?.items || []
    alerts.value = alertRes.data?.items || []
    kpSummary.value = kpRes.data || null
  } catch {
    ElMessage.error('加载数据失败')
  } finally {
    loading.value = false
  }
}

async function generateAlerts() {
  if (!selectedCourseId.value) return
  try {
    const res = await evalApi.generateAlerts(selectedCourseId.value)
    ElMessage.success(`生成 ${res.data?.alertsCreated ?? 0} 条预警`)
    loadAll()
  } catch {
    ElMessage.error('生成预警失败')
  }
}

async function resolveAlert(alertId: number) {
  await evalApi.resolveAlert(alertId)
  ElMessage.success('已处理')
  loadAll()
}

function viewDetail(row: FinalGrade) {
  ElMessage.info(`学生 ${row.studentName} 详情功能开发中`)
}

async function exportForStudent(row: FinalGrade) {
  try {
    const blob = await evalApi.exportGrades(row.courseId!)
    const url = URL.createObjectURL(blob as any)
    const a = document.createElement('a')
    a.href = url
    a.download = `grades_course_${row.courseId}.xlsx`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch {
    ElMessage.error('导出失败')
  }
}

function barWidth(count: number, total: number): string {
  if (!total) return '0%'
  return `${Math.round(count / total * 100)}%`
}

function barColor(range: string): string {
  const map: Record<string, string> = { '90-100': '#67c23a', '80-89': '#409eff', '70-79': '#e6a23c', '60-69': '#f56c6c', '<60': '#f56c6c' }
  return map[range] || '#909399'
}

function scoreColor(pct: number): string {
  if (pct >= 80) return '#67c23a'
  if (pct >= 60) return '#e6a23c'
  return '#f56c6c'
}

function alertTag(level: string): 'danger' | 'warning' | 'info' {
  if (level === 'CRITICAL') return 'danger'
  if (level === 'WARNING') return 'warning'
  return 'info'
}

function alertLabel(type: string): string {
  const map: Record<string, string> = {
    PROGRESS_LAGGING: '进度落后',
    INACTIVE: '长期不活跃',
    LOW_SCORE: '成绩过低',
    MULTIPLE_FAILURES: '多次未通过',
  }
  return map[type] || type
}

function letterTag(letter: string): 'success' | 'warning' | 'danger' | 'info' {
  if (['A+', 'A'].includes(letter)) return 'success'
  if (['B+', 'B'].includes(letter)) return 'info'
  if (letter === 'C') return 'warning'
  if (['D', 'F'].includes(letter)) return 'danger'
  return 'info'
}
</script>

<style scoped>
.score-analysis { padding: 24px; }
h2 { margin: 0 0 20px 0; font-size: 20px; }
.toolbar { display: flex; gap: 12px; margin-bottom: 20px; }
.content { display: flex; flex-direction: column; gap: 16px; }

.overview-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.ov-card { text-align: center; }
.ov-num { font-size: 32px; font-weight: 700; color: #409eff; }
.ov-label { font-size: 13px; color: #909399; margin-top: 4px; }

.charts-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }

.distribution-bars { display: flex; flex-direction: column; gap: 8px; }
.dist-bar-item { display: flex; align-items: center; gap: 12px; }
.dist-label { width: 50px; font-size: 13px; text-align: right; flex-shrink: 0; }
.dist-bar-wrapper { flex: 1; height: 24px; background: #f5f7fa; border-radius: 4px; overflow: hidden; }
.dist-bar-fill { height: 100%; border-radius: 4px; display: flex; align-items: center; padding: 0 8px; transition: width 0.5s; }
.dist-count { font-size: 12px; color: #fff; font-weight: 600; }

.kp-overview { display: flex; flex-direction: column; gap: 10px; }
.kp-ov-item { display: flex; align-items: center; gap: 12px; }
.kp-ov-name { width: 120px; font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex-shrink: 0; }

.card-header-row { display: flex; justify-content: space-between; align-items: center; }
</style>
