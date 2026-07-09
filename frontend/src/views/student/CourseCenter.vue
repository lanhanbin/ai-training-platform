<template>
  <div class="course-center-page">
    <!-- 顶部搜索栏 -->
    <div class="page-toolbar">
      <div class="toolbar-left">
        <el-input v-model="keyword" placeholder="搜索课程..." clearable class="search-input" @keyup.enter="doSearch" @clear="doSearch">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="filterDirection" placeholder="AI+X方向" clearable @change="doSearch">
          <el-option label="通用" value="通用" />
          <el-option label="智能制造" value="智能制造" />
          <el-option label="医疗健康" value="医疗健康" />
        </el-select>
      </div>
      <el-radio-group v-model="viewTab" size="small">
        <el-radio-button value="all">全部课程</el-radio-button>
        <el-radio-button value="mine">我的课程</el-radio-button>
      </el-radio-group>
    </div>

    <!-- 全部课程 -->
    <div v-if="viewTab === 'all'" v-loading="loading" class="course-grid">
      <div v-if="courses.length === 0 && !loading" class="empty-state">
        <span class="empty-icon">📚</span>
        <p>暂无可选课程</p>
      </div>
      <div v-for="course in courses" :key="course.id" class="course-card" @click="goDetail(course)">
        <div class="card-cover" :style="{ background: coverBg(course) }">
          <span class="cover-direction">{{ course.aiXDirection || '通用' }}</span>
          <el-tag size="small" effect="dark" style="background: rgba(255,255,255,0.25); border: none;">{{ difficultyLabel(course.difficulty) }}</el-tag>
        </div>
        <div class="card-body">
          <h3 class="card-title">{{ course.title }}</h3>
          <p class="card-desc">{{ course.description || '暂无简介' }}</p>
          <div class="card-meta">
            <span>{{ course.totalHours }} 学时</span>
            <span>{{ course.chapterCount }} 章节</span>
            <span v-if="course.creatorName">{{ course.creatorName }}</span>
          </div>
          <div v-if="course.tags && course.tags.length > 0" class="card-tags">
            <el-tag v-for="tag in course.tags.slice(0,4)" :key="tag" size="small" type="info">{{ tag }}</el-tag>
          </div>
        </div>
        <div class="card-footer">
          <el-button v-if="!enrolledIds.has(course.id)" type="primary" size="small" @click.stop="enrollCourse(course)">选课</el-button>
          <el-tag v-else type="success" size="small">已选课</el-tag>
        </div>
      </div>
    </div>

    <!-- 我的课程（含进度） -->
    <div v-else v-loading="progressLoading" class="my-course-list">
      <div v-if="myCourses.length === 0 && !progressLoading" class="empty-state">
        <span class="empty-icon">📋</span>
        <p>还没有选课，去 <el-link type="primary" @click="viewTab = 'all'">全部课程</el-link> 看看吧</p>
      </div>
      <div v-for="item in myCourses" :key="item.courseId" class="my-course-card" @click="goMyCourse(item.courseId)">
        <div class="my-cover" :style="{ background: progressCoverBg(item) }">
          <div class="progress-ring-wrap">
            <el-progress type="circle" :percentage="Math.round(item.progressPct || 0)" :width="64" :stroke-width="6" :color="progressColor(item.progressPct || 0)" />
          </div>
        </div>
        <div class="my-body">
          <h3>{{ item.courseTitle }}</h3>
          <div class="my-meta">
            <span>已完成 {{ item.completedSections || 0 }}/{{ item.totalSections || 0 }} 节</span>
            <span>实验 {{ item.completedLabs || 0 }}/{{ item.totalLabs || 0 }}</span>
          </div>
          <div v-if="item.totalScore != null" class="my-score">成绩：{{ item.totalScore }} 分</div>
          <div class="my-actions">
            <el-button size="small" text @click.stop="unenrollCourse(item)">退课</el-button>
          </div>
        </div>
      </div>
    </div>

    <!-- 分页 -->
    <div v-if="viewTab === 'all' && total > 0" class="pagination-wrap">
      <el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="prev, pager, next" @current-change="fetchCourses" />
    </div>

    <!-- 课程详情抽屉 -->
    <el-drawer v-model="drawerVisible" :title="detailCourse?.title" size="480px">
      <template v-if="detailCourse">
        <div class="detail-cover" :style="{ background: detailCoverBg }" />
        <div class="detail-section">
          <h4>课程简介</h4>
          <p>{{ detailCourse.description || '暂无简介' }}</p>
        </div>
        <div class="detail-section">
          <h4>基本信息</h4>
          <el-descriptions :column="2" size="small" border>
            <el-descriptions-item label="AI+X方向">{{ detailCourse.aiXDirection || '通用' }}</el-descriptions-item>
            <el-descriptions-item label="难度">{{ difficultyLabel(detailCourse.difficulty) }}</el-descriptions-item>
            <el-descriptions-item label="总学时">{{ detailCourse.totalHours }}</el-descriptions-item>
            <el-descriptions-item label="理论/实验">{{ detailCourse.theoryHours }} / {{ detailCourse.labHours }}</el-descriptions-item>
            <el-descriptions-item label="章节数">{{ detailCourse.chapterCount }}</el-descriptions-item>
            <el-descriptions-item label="授课教师">{{ detailCourse.creatorName }}</el-descriptions-item>
          </el-descriptions>
        </div>
        <div v-if="detailCourse.tags && detailCourse.tags.length" class="detail-section">
          <h4>标签</h4>
          <el-tag v-for="t in detailCourse.tags" :key="t" style="margin-right: 6px">{{ t }}</el-tag>
        </div>
        <div class="detail-actions">
          <el-button v-if="!enrolledIds.has(detailCourse.id)" type="primary" @click="enrollFromDrawer">立即选课</el-button>
          <el-tag v-else type="success">已选课</el-tag>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { courseApi, learningApi, type CourseListItem, type CourseDetail, type CourseProgress } from '@/api/endpoints'

const viewTab = ref<'all' | 'mine'>('all')
const keyword = ref('')
const filterDirection = ref('')
const page = ref(1)
const size = ref(12)

// ---- 全部课程 ----
const loading = ref(false)
const courses = ref<CourseListItem[]>([])
const total = ref(0)
const enrolledIds = ref(new Set<number>())

function fetchCourses() {
  loading.value = true
  courseApi.published({ keyword: keyword.value || undefined, direction: filterDirection.value || undefined, page: page.value, size: size.value })
    .then(res => {
      courses.value = res.data?.items || []
      total.value = res.data?.total || 0
    })
    .catch(() => ElMessage.error('加载课程失败'))
    .finally(() => (loading.value = false))
}
function doSearch() { page.value = 1; fetchCourses() }

// ---- 我的课程 ----
const progressLoading = ref(false)
const myCourses = ref<CourseProgress[]>([])

function fetchMyCourses() {
  progressLoading.value = true
  learningApi.myProgress()
    .then(res => {
      myCourses.value = (res.data || []) as CourseProgress[]
      enrolledIds.value = new Set(myCourses.value.map(m => m.courseId))
    })
    .catch(() => ElMessage.error('加载学习进度失败'))
    .finally(() => (progressLoading.value = false))
}

// ---- 选课/退课 ----
async function enrollCourse(c: CourseListItem) {
  try {
    await learningApi.enroll(c.id)
    ElMessage.success('选课成功')
    enrolledIds.value.add(c.id)
    fetchMyCourses()
  } catch (e: any) { ElMessage.error(e?.response?.data?.message || '选课失败') }
}
async function unenrollCourse(item: CourseProgress) {
  try {
    await learningApi.unenroll(item.courseId)
    ElMessage.success('已退课')
    enrolledIds.value.delete(item.courseId)
    fetchMyCourses()
  } catch (e: any) { ElMessage.error(e?.response?.data?.message || '退课失败') }
}

// ---- 课程详情 ----
const drawerVisible = ref(false)
const detailCourse = ref<CourseDetail | null>(null)
const detailCoverBg = computed(() => coverBg(detailCourse.value as any))

function goDetail(c: CourseListItem) {
  courseApi.detail(c.id).then(res => {
    detailCourse.value = res.data as CourseDetail
    drawerVisible.value = true
  })
}
function goMyCourse(courseId: number) {
  courseApi.detail(courseId).then(res => {
    detailCourse.value = res.data as CourseDetail
    drawerVisible.value = true
  })
}
function enrollFromDrawer() {
  if (detailCourse.value) {
    enrollCourse(detailCourse.value as any)
  }
}

// ---- 工具 ----
const difficultyLabel = (d: string) => ({ BEGINNER: '入门', INTERMEDIATE: '中级', ADVANCED: '高级' }[d] || d)
const coverBg = (c: any) => {
  const colors: Record<string, string> = { '通用': 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)', '智能制造': 'linear-gradient(135deg, #f093fb 0%, #f5576c 100%)', '医疗健康': 'linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)' }
  return colors[c?.aiXDirection || '通用'] || colors['通用']
}
const progressCoverBg = (item: CourseProgress) => {
  const colors = ['linear-gradient(135deg, #667eea 0%, #764ba2 100%)', 'linear-gradient(135deg, #f093fb 0%, #f5576c 100%)', 'linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)', 'linear-gradient(135deg, #a8edea 0%, #fed6e3 100%)']
  return colors[item.courseId % colors.length]
}
const progressColor = (pct: number) => pct >= 100 ? '#67c23a' : pct >= 60 ? '#409eff' : '#e6a23c'

onMounted(() => { fetchCourses(); fetchMyCourses() })
</script>

<style scoped>
.course-center-page { max-width: 1200px; margin: 0 auto; }
.page-toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; flex-wrap: wrap; gap: 12px; }
.toolbar-left { display: flex; gap: 10px; }
.search-input { width: 240px; }
.course-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 20px; }
.empty-state { grid-column: 1 / -1; text-align: center; padding: 80px 0; color: #909399; }
.empty-icon { font-size: 48px; display: block; margin-bottom: 12px; }
.course-card { background: #fff; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 12px rgba(0,0,0,.06); transition: all .3s; cursor: pointer; border: 1px solid #ebeef5; }
.course-card:hover { box-shadow: 0 6px 24px rgba(0,0,0,.1); transform: translateY(-2px); }
.card-cover { height: 90px; display: flex; align-items: flex-start; justify-content: space-between; padding: 12px 16px; }
.cover-direction { color: #fff; font-size: 13px; background: rgba(255,255,255,.2); padding: 2px 10px; border-radius: 10px; }
.card-body { padding: 14px 16px; }
.card-title { font-size: 15px; font-weight: 600; margin: 0 0 6px; }
.card-desc { font-size: 13px; color: #909399; margin: 0 0 10px; line-height: 1.5; min-height: 36px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.card-meta { display: flex; gap: 12px; font-size: 12px; color: #909399; }
.card-tags { margin-top: 8px; display: flex; gap: 4px; flex-wrap: wrap; }
.card-footer { padding: 0 16px 14px; }

/* 我的课程 */
.my-course-list { display: flex; flex-direction: column; gap: 14px; }
.my-course-card { background: #fff; border-radius: 12px; box-shadow: 0 2px 12px rgba(0,0,0,.06); display: flex; cursor: pointer; transition: all .3s; border: 1px solid #ebeef5; overflow: hidden; }
.my-course-card:hover { box-shadow: 0 6px 24px rgba(0,0,0,.1); }
.my-cover { width: 120px; display: flex; align-items: center; justify-content: center; padding: 16px; }
.my-body { flex: 1; padding: 16px 16px 16px 0; }
.my-body h3 { font-size: 15px; font-weight: 600; margin: 0 0 8px; }
.my-meta { font-size: 13px; color: #606266; margin-bottom: 4px; display: flex; gap: 16px; }
.my-score { font-size: 14px; color: #409eff; font-weight: 500; margin-top: 4px; }
.my-actions { margin-top: 8px; }

.pagination-wrap { margin-top: 24px; display: flex; justify-content: center; }

/* 详情抽屉 */
.detail-cover { height: 140px; border-radius: 8px; margin-bottom: 16px; }
.detail-section { margin-bottom: 20px; }
.detail-section h4 { font-size: 14px; font-weight: 600; margin-bottom: 8px; color: #303133; }
.detail-section p { font-size: 14px; color: #606266; line-height: 1.7; }
.detail-actions { margin-top: 24px; text-align: center; }
</style>
