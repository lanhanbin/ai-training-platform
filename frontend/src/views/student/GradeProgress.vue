<template>
  <div class="grade-progress">
    <h2>成绩与进度</h2>

    <!-- 课程选择器 -->
    <div class="course-filter">
      <el-select v-model="selectedCourseId" placeholder="选择课程" @change="loadAll">
        <el-option v-for="c in enrolledCourses" :key="c.courseId" :label="c.courseTitle" :value="c.courseId" />
      </el-select>
    </div>

    <div v-if="selectedCourseId" class="content-grid">
      <!-- 总评卡片 -->
      <el-card class="summary-card">
        <template #header><span>课程总评</span></template>
        <div class="final-grade">
          <el-progress type="circle" :percentage="finalGrade?.totalScore ?? 0" :width="140">
            <span class="grade-letter">{{ finalGrade?.gradeLetter ?? 'N/A' }}</span>
          </el-progress>
          <div class="grade-detail">
            <div><span>班级排名</span><b>{{ finalGrade?.rankInClass ?? '-' }} / {{ finalGrade?.totalStudents ?? '-' }}</b></div>
            <div><span>实验平均</span><b>{{ finalGrade?.experimentAvg ?? '-' }}</b></div>
            <div><span>作业平均</span><b>{{ finalGrade?.assignmentAvg ?? '-' }}</b></div>
            <div v-if="finalGrade?.examScore"><span>考试</span><b>{{ finalGrade.examScore }}</b></div>
          </div>
        </div>
      </el-card>

      <!-- 成绩分布 -->
      <el-card class="distribution-card">
        <template #header><span>各模块成绩</span></template>
        <div v-if="gradeList.length" class="grade-bars">
          <div v-for="g in gradeList" :key="g.id" class="grade-bar-item">
            <div class="bar-label">
              <span class="bar-cat">{{ categoryLabel(g.category) }}</span>
              <span class="bar-title">{{ g.sourceTitle || `#${g.sourceId}` }}</span>
            </div>
            <el-progress
              :percentage="Math.round(g.score / g.maxScore * 100)"
              :color="scoreColor(g.score / g.maxScore * 100)"
              :format="() => `${g.score}/${g.maxScore}`"
            />
          </div>
        </div>
        <el-empty v-else description="暂无成绩记录" />
      </el-card>

      <!-- 知识点掌握度 -->
      <el-card class="knowledge-card">
        <template #header>
          <div class="card-header-row">
            <span>知识点掌握度</span>
            <el-tag v-if="knowledgeTotal" size="small" :type="avgMastery >= 80 ? 'success' : avgMastery >= 60 ? 'warning' : 'danger'">
              平均 {{ avgMastery }}%
            </el-tag>
          </div>
        </template>
        <div v-if="knowledgeItems.length" class="knowledge-list">
          <div v-for="kp in knowledgeItems" :key="kp.kpId" class="kp-item">
            <div class="kp-header">
              <span class="kp-name">{{ kp.kpName }}</span>
              <span class="kp-level" :class="masteryClass(kp.masteryLevel)">{{ kp.masteryLevel }}%</span>
            </div>
            <el-progress
              :percentage="kp.masteryLevel"
              :stroke-width="8"
              :color="scoreColor(kp.masteryLevel)"
            />
          </div>
        </div>
        <el-empty v-else description="暂无知识点数据" />
      </el-card>

      <!-- 学习行为 -->
      <el-card class="behavior-card">
        <template #header><span>学习行为</span></template>
        <div v-if="behavior" class="behavior-stats">
          <div class="stat-item">
            <span class="stat-value">{{ behavior.summary.totalOnlineHours }}h</span>
            <span class="stat-label">在线时长</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ behavior.summary.totalExperiments }}</span>
            <span class="stat-label">完成实验</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ behavior.summary.totalQuestions }}</span>
            <span class="stat-label">AI 提问</span>
          </div>
          <div class="stat-item">
            <span class="stat-value">{{ behavior.summary.totalInteractions }}</span>
            <span class="stat-label">互动次数</span>
          </div>
        </div>
        <el-empty v-else description="暂无行为数据" />
      </el-card>
    </div>

    <el-empty v-else description="请先选择课程查看成绩与进度" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { learningApi, evalApi, type CourseProgress, type GradeRecord, type BehaviorRecord, type KnowledgeMastery, type FinalGrade } from '@/api/endpoints'

const selectedCourseId = ref<number | null>(null)
const enrolledCourses = ref<CourseProgress[]>([])
const gradeList = ref<GradeRecord[]>([])
const finalGrade = ref<FinalGrade | null>(null)
const knowledgeItems = ref<KnowledgeMastery[]>([])
const knowledgeTotal = ref(0)
const avgMastery = ref(0)
const behavior = ref<BehaviorRecord | null>(null)

onMounted(async () => {
  const res = await learningApi.myProgress()
  enrolledCourses.value = res.data || []
  if (enrolledCourses.value.length > 0) {
    selectedCourseId.value = enrolledCourses.value[0].courseId
    loadAll()
  }
})

async function loadAll() {
  if (!selectedCourseId.value) return
  const cid = selectedCourseId.value

  try {
    const [gradesRes, masteryRes, behaviorRes] = await Promise.all([
      evalApi.getGrades({ courseId: cid }),
      evalApi.getKnowledgeMatrix(0, cid),
      evalApi.getBehavior(0, cid, 30),
    ])

    gradeList.value = gradesRes.data?.items || []
    knowledgeItems.value = masteryRes.data?.items || []
    knowledgeTotal.value = masteryRes.data?.totalKps || 0
    avgMastery.value = masteryRes.data?.avgMastery || 0
    behavior.value = behaviorRes.data || null

    // 计算总评
    try {
      const finalRes = await evalApi.calcFinalGrade(0, cid)
      finalGrade.value = finalRes.data || null
    } catch {
      finalGrade.value = null
    }
  } catch {
    // silently fail
  }
}

function categoryLabel(cat: string): string {
  const map: Record<string, string> = {
    EXPERIMENT: '实验',
    ASSIGNMENT: '作业',
    EXAM: '考试',
    PROJECT: '项目',
    ATTENDANCE: '出勤',
  }
  return map[cat] || cat
}

function scoreColor(pct: number): string {
  if (pct >= 80) return '#67c23a'
  if (pct >= 60) return '#e6a23c'
  return '#f56c6c'
}

function masteryClass(level: number): string {
  if (level >= 80) return 'strong'
  if (level >= 60) return 'moderate'
  return 'weak'
}
</script>

<style scoped>
.grade-progress { padding: 24px; }
h2 { margin: 0 0 20px 0; font-size: 20px; }
.course-filter { margin-bottom: 20px; }
.content-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }

.summary-card .final-grade {
  display: flex; align-items: center; gap: 32px; justify-content: center;
}
.grade-letter { font-size: 36px; font-weight: 700; color: #409eff; }
.grade-detail { display: grid; grid-template-columns: 1fr 1fr; gap: 8px 24px; }
.grade-detail div { text-align: center; }
.grade-detail span { display: block; font-size: 12px; color: #909399; }
.grade-detail b { display: block; font-size: 18px; }

.grade-bars { display: flex; flex-direction: column; gap: 14px; }
.grade-bar-item .bar-label {
  display: flex; justify-content: space-between; margin-bottom: 4px; font-size: 13px;
}
.bar-cat { color: #909399; }
.bar-title { font-weight: 500; }

.card-header-row { display: flex; justify-content: space-between; align-items: center; }

.knowledge-list { display: flex; flex-direction: column; gap: 12px; }
.kp-item .kp-header { display: flex; justify-content: space-between; margin-bottom: 4px; font-size: 13px; }
.kp-name { font-weight: 500; }
.kp-level { font-weight: 600; }
.kp-level.strong { color: #67c23a; }
.kp-level.moderate { color: #e6a23c; }
.kp-level.weak { color: #f56c6c; }

.behavior-stats { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
.stat-item { text-align: center; }
.stat-value { display: block; font-size: 28px; font-weight: 700; color: #409eff; }
.stat-label { display: block; font-size: 12px; color: #909399; margin-top: 4px; }
</style>
