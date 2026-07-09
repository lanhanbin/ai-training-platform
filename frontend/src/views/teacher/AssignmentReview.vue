<template>
  <div class="assignment-review">
    <h2>作业批改</h2>

    <!-- 筛选栏 -->
    <div class="toolbar">
      <el-select v-model="filterType" placeholder="批改类型" style="width: 160px" @change="loadList">
        <el-option label="实验报告" value="EXPERIMENT_REPORT" />
        <el-option label="作业" value="ASSIGNMENT" />
        <el-option label="考试" value="EXAM_ESSAY" />
      </el-select>
      <el-input v-model="searchKeyword" placeholder="学生姓名/报告标题" style="width: 240px" clearable @keyup.enter="loadList" />
      <el-button type="primary" @click="loadList">查询</el-button>
    </div>

    <div class="content">
      <!-- 待批改列表 -->
      <div class="list-panel">
        <el-card>
          <template #header><span>待批改列表</span></template>
          <el-table :data="pendingList" stripe size="small" highlight-current-row @row-click="selectItem">
            <el-table-column prop="studentName" label="学生" width="100" />
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 'SUBMITTED' ? 'warning' : row.status === 'GRADED' ? 'success' : 'info'" size="small">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="submittedAt" label="提交时间" width="160">
              <template #default="{ row }">{{ row.submittedAt?.slice(0, 16) || '-' }}</template>
            </el-table-column>
            <el-table-column label="AI评分" width="80" align="center">
              <template #default="{ row }">{{ row.aiScore ?? '-' }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!pendingList.length" description="暂无待批改内容" />
        </el-card>
      </div>

      <!-- 批改详情 -->
      <div class="detail-panel" v-if="selectedItem">
        <el-card>
          <template #header>
            <div class="card-header-row">
              <span>{{ selectedItem.title }}</span>
              <span class="student-info">{{ selectedItem.studentName }} · {{ selectedItem.submittedAt?.slice(0, 16) }}</span>
            </div>
          </template>

          <!-- 报告内容 -->
          <div class="report-content" v-html="renderedContent"></div>

          <!-- AI 评分结果 -->
          <el-divider />
          <div class="ai-grading-section">
            <h4>
              AI 辅助评分
              <el-tag v-if="aiResult" size="small" :type="aiResult.confidence >= 0.5 ? 'success' : 'warning'">
                置信度 {{ Math.round(aiResult.confidence * 100) }}%
              </el-tag>
            </h4>

            <div v-if="aiLoading" class="ai-loading">
              <el-icon class="is-loading"><svg viewBox="0 0 1024 1024" width="1em" height="1em"><path d="..." fill="currentColor"/></svg></el-icon>
              AI 正在评分中...
            </div>

            <div v-else-if="aiResult" class="ai-result">
              <div class="ai-total-score">
                <el-progress type="circle" :percentage="aiResult.score" :width="100" :color="scoreColor(aiResult.score)" />
              </div>
              <div class="ai-dimensions">
                <div v-for="dim in aiResult.dimensions" :key="dim.dim" class="dim-item">
                  <div class="dim-header">
                    <span>{{ dim.dim }}</span>
                    <span class="dim-score">{{ dim.score }}</span>
                  </div>
                  <el-progress :percentage="dim.score" :stroke-width="6" :color="scoreColor(dim.score)" />
                  <p class="dim-comment" v-if="dim.comment">{{ dim.comment }}</p>
                </div>
              </div>
              <div class="ai-feedback" v-if="aiResult.feedback">
                <h5>综合评语</h5>
                <p>{{ aiResult.feedback }}</p>
              </div>
            </div>

            <el-button v-else type="primary" @click="aiGrade">AI 自动评分</el-button>
          </div>

          <!-- 人工调整 -->
          <el-divider />
          <div class="human-adjust-section">
            <h4>人工调整</h4>
            <el-form label-width="100px" size="small">
              <el-form-item label="最终分数">
                <el-input-number v-model="humanScore" :min="0" :max="100" :precision="1" />
              </el-form-item>
              <el-form-item label="评语">
                <el-input v-model="humanComment" type="textarea" :rows="3" placeholder="输入批改评语..." />
              </el-form-item>
              <el-form-item>
                <el-button type="success" @click="submitHumanGrade">提交人工评分</el-button>
                <el-button @click="checkPlagiarism" :loading="plagiarismLoading">查重检测</el-button>
              </el-form-item>
            </el-form>

            <!-- 查重结果 -->
            <div v-if="plagiarismResult" class="plagiarism-result">
              <h5>
                查重结果
                <el-tag v-if="plagiarismResult.plagiarismCount > 0" type="danger" size="small">
                  发现 {{ plagiarismResult.plagiarismCount }} 份疑似抄袭
                </el-tag>
                <el-tag v-else type="success" size="small">未发现抄袭</el-tag>
              </h5>
              <div v-if="plagiarismResult.similarReports?.length" class="similar-list">
                <div v-for="r in plagiarismResult.similarReports.slice(0, 5)" :key="r.reportId" class="similar-item" :class="{ plagiarism: r.isPlagiarism }">
                  <span>报告 #{{ r.reportId }}（用户 #{{ r.userId }}）</span>
                  <el-progress :percentage="r.similarity" :stroke-width="8" :color="r.isPlagiarism ? '#f56c6c' : '#e6a23c'" />
                  <span class="sim-pct">{{ r.similarity }}% · {{ r.overlapCount }} 句重叠</span>
                </div>
              </div>
            </div>
          </div>
        </el-card>
      </div>

      <div class="detail-panel empty-detail" v-else>
        <el-empty description="请在左侧选择待批改内容" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { evalApi, type AiGradingResult } from '@/api/endpoints'

const filterType = ref('EXPERIMENT_REPORT')
const searchKeyword = ref('')

interface PendingItem {
  id: number
  title: string
  studentName: string
  content: string
  status: string
  submittedAt: string
  aiScore: number | null
}

const pendingList = ref<PendingItem[]>([])
const selectedItem = ref<PendingItem | null>(null)

const aiLoading = ref(false)
const aiResult = ref<AiGradingResult | null>(null)

const humanScore = ref(80)
const humanComment = ref('')
const plagiarismLoading = ref(false)
const plagiarismResult = ref<any>(null)

const renderedContent = computed(() => {
  if (!selectedItem.value?.content) return '<p>暂无内容</p>'
  return selectedItem.value.content
    .replace(/\n/g, '<br>')
    .replace(/(#{1,6}\s.*)/g, '<strong>$1</strong>')
})

function loadList() {
  // Mock data — 实际环境调用 labApi.getMyReports 等接口
  pendingList.value = [
    {
      id: 1,
      title: '机器学习实验报告 — 决策树分类器',
      studentName: '张三',
      content: '# 实验报告\n\n## 实验目的\n本实验旨在理解决策树分类器的基本原理...\n\n## 实验方法\n使用 scikit-learn 的 DecisionTreeClassifier...\n\n## 实验结果\n模型在测试集上准确率达到 92.3%...\n\n## 讨论\n决策树模型在本次实验中表现良好，但存在过拟合风险...',
      status: 'SUBMITTED',
      submittedAt: '2026-07-08 15:30',
      aiScore: null,
    },
    {
      id: 2,
      title: 'Python 数据分析实验报告',
      studentName: '李四',
      content: '# Python 数据分析实验\n\n使用 pandas 和 matplotlib 对销售数据进行了分析，发现 Q2 季度销售额增长 15%...',
      status: 'SUBMITTED',
      submittedAt: '2026-07-08 16:20',
      aiScore: 82,
    },
    {
      id: 3,
      title: '计算机视觉实验报告 — 图像分类',
      studentName: '王五',
      content: '# 图像分类实验\n\n## 实验目的\n掌握 CNN 图像分类的基本流程...\n\n## 方法\n使用 ResNet-50 预训练模型进行迁移学习...',
      status: 'SUBMITTED',
      submittedAt: '2026-07-07 10:00',
      aiScore: null,
    },
  ]
}

function selectItem(item: PendingItem) {
  selectedItem.value = item
  aiResult.value = null
  plagiarismResult.value = null
  humanScore.value = item.aiScore || 80
  humanComment.value = ''
}

async function aiGrade() {
  if (!selectedItem.value) return
  aiLoading.value = true
  try {
    const res = await evalApi.aiGradeReport({
      targetType: filterType.value,
      targetId: selectedItem.value.id,
      content: selectedItem.value.content,
      title: selectedItem.value.title,
    })
    aiResult.value = res.data || null
    ElMessage.success('AI 评分完成')
  } catch {
    ElMessage.error('AI 评分失败')
  } finally {
    aiLoading.value = false
  }
}

async function submitHumanGrade() {
  if (!selectedItem.value) return
  try {
    await evalApi.submitGrade({
      userId: 0,
      courseId: 1,
      category: filterType.value === 'EXPERIMENT_REPORT' ? 'EXPERIMENT' : 'ASSIGNMENT',
      sourceId: selectedItem.value.id,
      score: humanScore.value,
      sourceTitle: selectedItem.value.title,
      comment: humanComment.value,
      aiGraded: !!aiResult.value,
    })
    ElMessage.success('评分已提交')
    selectedItem.value.status = 'GRADED'
  } catch {
    ElMessage.error('提交失败')
  }
}

async function checkPlagiarism() {
  if (!selectedItem.value) return
  plagiarismLoading.value = true
  try {
    const res = await evalApi.checkSimilarity(selectedItem.value.id)
    plagiarismResult.value = res.data || null
    if (plagiarismResult.value?.plagiarismCount > 0) {
      ElMessage.warning(`发现 ${plagiarismResult.value.plagiarismCount} 份疑似抄袭`)
    } else {
      ElMessage.success('查重完成，未发现抄袭')
    }
  } catch {
    ElMessage.error('查重失败')
  } finally {
    plagiarismLoading.value = false
  }
}

function statusLabel(status: string): string {
  const map: Record<string, string> = { DRAFT: '草稿', SUBMITTED: '待批改', GRADED: '已批改' }
  return map[status] || status
}

function scoreColor(pct: number): string {
  if (pct >= 80) return '#67c23a'
  if (pct >= 60) return '#e6a23c'
  return '#f56c6c'
}

loadList()
</script>

<style scoped>
.assignment-review { padding: 24px; }
h2 { margin: 0 0 20px 0; font-size: 20px; }
.toolbar { display: flex; gap: 12px; margin-bottom: 16px; }

.content { display: flex; gap: 16px; min-height: calc(100vh - 180px); }
.list-panel { width: 380px; flex-shrink: 0; }
.detail-panel { flex: 1; }
.empty-detail { display: flex; align-items: center; justify-content: center; }

.card-header-row { display: flex; justify-content: space-between; align-items: center; }
.student-info { font-size: 13px; color: #909399; font-weight: normal; }

.report-content {
  padding: 16px; background: #f8f9fa; border-radius: 6px;
  max-height: 300px; overflow-y: auto; font-size: 14px; line-height: 1.8;
}

.ai-grading-section h4 { margin: 0 0 12px 0; display: flex; align-items: center; gap: 8px; }
.ai-loading { text-align: center; padding: 24px; color: #909399; }

.ai-result { display: flex; flex-wrap: wrap; gap: 20px; align-items: flex-start; }
.ai-total-score { flex-shrink: 0; }
.ai-dimensions { flex: 1; min-width: 300px; display: flex; flex-direction: column; gap: 10px; }
.dim-item .dim-header { display: flex; justify-content: space-between; font-size: 13px; margin-bottom: 2px; }
.dim-score { font-weight: 600; }
.dim-comment { font-size: 12px; color: #909399; margin: 4px 0 0 0; }

.ai-feedback { width: 100%; }
.ai-feedback h5 { margin: 0 0 8px 0; }
.ai-feedback p { font-size: 14px; line-height: 1.7; color: #606266; }

.human-adjust-section h4 { margin: 0 0 12px 0; }

.plagiarism-result { margin-top: 12px; }
.plagiarism-result h5 { margin: 0 0 8px 0; display: flex; align-items: center; gap: 8px; }
.similar-list { display: flex; flex-direction: column; gap: 8px; }
.similar-item {
  display: flex; align-items: center; gap: 12px; padding: 8px 12px;
  background: #f8f9fa; border-radius: 4px; font-size: 13px;
}
.similar-item.plagiarism { background: #fef0f0; border: 1px solid #fde2e2; }
.sim-pct { font-size: 12px; color: #909399; white-space: nowrap; }
</style>
