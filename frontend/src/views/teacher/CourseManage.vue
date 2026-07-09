<template>
  <div class="course-manage-page">
    <!-- 顶部操作栏 -->
    <div class="page-toolbar">
      <div class="toolbar-left">
        <el-select v-model="filterStatus" placeholder="全部状态" clearable class="filter-select">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已归档" value="ARCHIVED" />
        </el-select>
        <el-select v-model="filterDirection" placeholder="AI+X方向" clearable class="filter-select">
          <el-option label="通用" value="通用" />
          <el-option label="智能制造" value="智能制造" />
          <el-option label="医疗健康" value="医疗健康" />
        </el-select>
        <el-select v-model="filterDifficulty" placeholder="难度" clearable class="filter-select">
          <el-option label="入门" value="BEGINNER" />
          <el-option label="中级" value="INTERMEDIATE" />
          <el-option label="高级" value="ADVANCED" />
        </el-select>
      </div>
      <div class="toolbar-right">
        <el-button type="primary" :icon="Plus" @click="showCreateDialog">新建课程</el-button>
      </div>
    </div>

    <!-- 课程卡片网格 -->
    <div v-loading="loading" class="course-grid">
      <div v-if="courses.length === 0 && !loading" class="empty-state">
        <span class="empty-icon">📚</span>
        <p>还没有课程，点击"新建课程"开始创建</p>
      </div>

      <div v-for="course in courses" :key="course.id" class="course-card" :class="'status-' + course.status.toLowerCase()">
        <div class="card-cover" :style="{ background: coverBg(course) }">
          <span class="cover-direction">{{ course.aiXDirection || '通用' }}</span>
          <el-tag :type="statusType(course.status)" size="small" class="cover-status">
            {{ statusLabel(course.status) }}
          </el-tag>
        </div>
        <div class="card-body">
          <h3 class="card-title" :title="course.title">{{ course.title }}</h3>
          <p class="card-desc">{{ truncate(course.description, 60) }}</p>
          <div class="card-meta">
            <span>{{ difficultyLabel(course.difficulty) }}</span>
            <span>{{ course.totalHours }} 学时</span>
            <span>{{ course.chapterCount }} 章节</span>
          </div>
          <div v-if="course.tags && course.tags.length > 0" class="card-tags">
            <el-tag v-for="tag in course.tags.slice(0,3)" :key="tag" size="small" type="info">{{ tag }}</el-tag>
          </div>
        </div>
        <div class="card-actions">
          <el-button size="small" text @click="editCourse(course)">编辑</el-button>
          <template v-if="course.status === 'DRAFT'">
            <el-button size="small" text type="success" @click="publishCourse(course)">发布</el-button>
          </template>
          <template v-if="course.status === 'PUBLISHED'">
            <el-button size="small" text type="warning" @click="archiveCourse(course)">归档</el-button>
          </template>
          <template v-if="course.status === 'ARCHIVED'">
            <el-button size="small" text type="primary" @click="revertCourse(course)">恢复草稿</el-button>
          </template>
          <el-popconfirm title="确定删除此课程？" confirm-button-text="删除" @confirm="deleteCourse(course)">
            <template #reference>
              <el-button size="small" text type="danger">删除</el-button>
            </template>
          </el-popconfirm>
        </div>
      </div>
    </div>

    <!-- 分页 -->
    <div v-if="total > 0" class="pagination-wrap">
      <el-pagination
        v-model:current-page="page"
        :page-size="size"
        :total="total"
        layout="prev, pager, next"
        @current-change="fetchCourses"
      />
    </div>

    <!-- 创建/编辑课程对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEditing ? '编辑课程' : '新建课程'"
      width="640px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="课程名称" prop="title">
          <el-input v-model="form.title" placeholder="请输入课程名称" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="课程简介" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="简要描述课程内容和目标" maxlength="500" show-word-limit />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="AI+X方向">
              <el-select v-model="form.aiXDirection" placeholder="选择方向" clearable>
                <el-option label="通用" value="通用" />
                <el-option label="智能制造" value="智能制造" />
                <el-option label="医疗健康" value="医疗健康" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="难度等级">
              <el-select v-model="form.difficulty" placeholder="选择难度">
                <el-option label="入门" value="BEGINNER" />
                <el-option label="中级" value="INTERMEDIATE" />
                <el-option label="高级" value="ADVANCED" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="标签">
          <div class="tag-input-wrap">
            <el-tag
              v-for="(tag, idx) in (form.tags as string[])"
              :key="idx"
              closable
              @close="removeTag(idx)"
              style="margin-right: 6px"
            >
              {{ tag }}
            </el-tag>
            <el-input
              v-if="tagInputVisible"
              ref="tagInputRef"
              v-model="tagInputValue"
              size="small"
              style="width: 100px"
              @keyup.enter="addTag"
              @blur="addTag"
            />
            <el-button v-else size="small" @click="showTagInput">+ 添加标签</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">
          {{ isEditing ? '保存更改' : '创建课程' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 章节编辑对话框 -->
    <el-dialog
      v-model="chapterDialogVisible"
      :title="`编辑章节 — ${editingCourseTitle}`"
      width="800px"
      destroy-on-close
    >
      <div v-loading="chapterLoading" class="chapter-list">
        <div v-for="(ch, ci) in chapters" :key="ci" class="chapter-item">
          <div class="chapter-header">
            <span class="chapter-index">第{{ ci + 1 }}章</span>
            <el-input v-model="ch.title" class="chapter-title-input" placeholder="章节标题" />
            <el-input-number v-model="ch.sortOrder" :min="0" size="small" style="width: 90px" />
            <el-button type="danger" size="small" text @click="removeChapterItem(ci)">删除</el-button>
          </div>
          <div class="section-list">
            <div v-for="(sec, si) in ch.sections" :key="si" class="section-item">
              <span class="section-icon">{{ sec.sectionType === 'LAB' ? '🧪' : sec.sectionType === 'QUIZ' ? '📝' : '📖' }}</span>
              <el-input v-model="sec.title" size="small" placeholder="节标题" />
              <el-select v-model="sec.sectionType" size="small" style="width: 90px">
                <el-option label="理论" value="THEORY" />
                <el-option label="实验" value="LAB" />
                <el-option label="测验" value="QUIZ" />
              </el-select>
              <el-input-number v-model="sec.estimatedMinutes" :min="15" :step="15" size="small" style="width: 80px" placeholder="分钟" />
              <el-button size="small" text type="danger" @click="removeSectionItem(ci, si)">×</el-button>
            </div>
            <el-button size="small" text type="primary" @click="addSectionItem(ci)">+ 添加节</el-button>
          </div>
        </div>
        <el-button style="margin-top: 12px" @click="addChapterItem">+ 添加章节</el-button>
      </div>
      <template #footer>
        <el-button @click="chapterDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="chapterSubmitting" @click="saveChapters">保存章节</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, nextTick } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { courseApi, type CourseListItem, type ChapterItem } from '@/api/endpoints'

// ---- 列表 ----
const loading = ref(false)
const courses = ref<CourseListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(12)
const filterStatus = ref('')
const filterDirection = ref('')
const filterDifficulty = ref('')

watch([filterStatus, filterDirection, filterDifficulty], () => {
  page.value = 1
  fetchCourses()
})

function fetchCourses() {
  loading.value = true
  courseApi.myCourses({ page: page.value, size: size.value })
    .then(res => {
      courses.value = res.data?.items || []
      total.value = res.data?.total || 0
    })
    .catch(() => ElMessage.error('加载课程列表失败'))
    .finally(() => (loading.value = false))
}

onMounted(fetchCourses)

// ---- 工具 ----
const statusLabel = (s: string) => ({ DRAFT: '草稿', PUBLISHED: '已发布', ARCHIVED: '已归档' }[s] || s)
const statusType = (s: string): 'info' | 'success' | 'warning' | 'danger' =>
  ({ DRAFT: 'info', PUBLISHED: 'success', ARCHIVED: 'warning' }[s] || 'info') as 'info' | 'success' | 'warning' | 'danger'
const difficultyLabel = (d: string) => ({ BEGINNER: '入门', INTERMEDIATE: '中级', ADVANCED: '高级' }[d] || d)
const coverBg = (c: CourseListItem) => {
  const colors: Record<string, string> = { '通用': 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)', '智能制造': 'linear-gradient(135deg, #f093fb 0%, #f5576c 100%)', '医疗健康': 'linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)' }
  return colors[c.aiXDirection || '通用'] || colors['通用']
}
const truncate = (s: string | null | undefined, n: number) => s ? (s.length > n ? s.slice(0, n) + '...' : s) : ''

// ---- 创建/编辑 ----
const dialogVisible = ref(false)
const isEditing = ref(false)
const editingId = ref<number | null>(null)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({ title: '', description: '', aiXDirection: '', difficulty: 'BEGINNER', tags: [] as string[] })
const rules: FormRules = { title: [{ required: true, message: '请输入课程名称', trigger: 'blur' }] }

const tagInputVisible = ref(false)
const tagInputValue = ref('')
const tagInputRef = ref<any>()

function showCreateDialog() {
  isEditing.value = false
  dialogVisible.value = true
}

function editCourse(course: CourseListItem) {
  isEditing.value = true
  editingId.value = course.id
  form.title = course.title
  form.description = course.description || ''
  form.aiXDirection = course.aiXDirection || ''
  form.difficulty = course.difficulty
  form.tags = [...(course.tags || [])]
  dialogVisible.value = true
}

function resetForm() {
  form.title = ''; form.description = ''; form.aiXDirection = ''; form.difficulty = 'BEGINNER'; form.tags = []
  editingId.value = null
}

function showTagInput() { tagInputVisible.value = true; nextTick(() => tagInputRef.value?.focus()) }

function addTag() {
  const v = tagInputValue.value.trim()
  if (v && !form.tags.includes(v)) form.tags.push(v)
  tagInputVisible.value = false; tagInputValue.value = ''
}

function removeTag(i: number) { form.tags.splice(i, 1) }

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    if (isEditing.value && editingId.value) {
      await courseApi.update(editingId.value, { ...form, difficulty: form.difficulty as 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' })
      ElMessage.success('课程已更新')
    } else {
      await courseApi.create({ ...form })
      ElMessage.success('课程已创建')
    }
    dialogVisible.value = false
    fetchCourses()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

// ---- 状态操作 ----
async function publishCourse(c: CourseListItem) {
  try { await courseApi.publish(c.id); ElMessage.success('课程已发布'); fetchCourses() }
  catch (e: any) { ElMessage.error(e?.response?.data?.message || '发布失败') }
}
async function archiveCourse(c: CourseListItem) {
  try { await courseApi.archive(c.id); ElMessage.success('课程已归档'); fetchCourses() }
  catch (e: any) { ElMessage.error(e?.response?.data?.message || '归档失败') }
}
async function revertCourse(c: CourseListItem) {
  try { await courseApi.revertDraft(c.id); ElMessage.success('已恢复为草稿'); fetchCourses() }
  catch (e: any) { ElMessage.error(e?.response?.data?.message || '操作失败') }
}
async function deleteCourse(c: CourseListItem) {
  try { await courseApi.delete(c.id); ElMessage.success('课程已删除'); fetchCourses() }
  catch (e: any) { ElMessage.error(e?.response?.data?.message || '删除失败') }
}

// ---- 章节编辑 ----
const chapterDialogVisible = ref(false)
const chapterLoading = ref(false)
const chapterSubmitting = ref(false)
const chapters = ref<(ChapterItem & { sections: any[] })[]>([])
const editingCourseTitle = ref('')
const editingCourseId = ref<number | null>(null)

function showChaptersDialog(course: CourseListItem) {
  editingCourseId.value = course.id
  editingCourseTitle.value = course.title
  chapterLoading.value = true
  chapters.value = []
  chapterDialogVisible.value = true
  courseApi.detail(course.id)
    .then(res => {
      // detail 返回完整树结构
      chapters.value = []
    })
    .catch(() => ElMessage.error('加载章节失败'))
    .finally(() => (chapterLoading.value = false))
}

function addChapterItem() {
  chapters.value.push({ id: 0, courseId: editingCourseId.value || 0, title: '', description: '', sortOrder: chapters.value.length, theoryHours: 0, labHours: 0, sectionCount: 0, sections: [], createdAt: '' })
}

function removeChapterItem(i: number) { chapters.value.splice(i, 1) }

function addSectionItem(ci: number) {
  chapters.value[ci].sections.push({ id: 0, chapterId: 0, title: '', description: '', sectionType: 'THEORY', sortOrder: chapters.value[ci].sections.length, estimatedMinutes: 45, knowledgePoints: [], createdAt: '' })
}

function removeSectionItem(ci: number, si: number) { chapters.value[ci].sections.splice(si, 1) }

async function saveChapters() {
  if (!editingCourseId.value) return
  chapterSubmitting.value = true
  try {
    for (const ch of chapters.value) {
      let chapterId = ch.id
      if (ch.id === 0) {
        const res = await courseApi.addChapter(editingCourseId.value, { title: ch.title || '未命名章节', description: ch.description, sections: ch.sections.map(s => ({ title: s.title || '未命名节', sectionType: s.sectionType, estimatedMinutes: s.estimatedMinutes })) })
        chapterId = res.data.id
      } else {
        await courseApi.updateChapter(editingCourseId.value, ch.id, { title: ch.title, description: ch.description, sections: ch.sections.map(s => ({ title: s.title || '未命名节', sectionType: s.sectionType, estimatedMinutes: s.estimatedMinutes })) })
      }
    }
    ElMessage.success('章节已保存')
    chapterDialogVisible.value = false
    fetchCourses()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '保存失败')
  } finally {
    chapterSubmitting.value = false
  }
}
</script>

<style scoped>
.course-manage-page { padding: 0; max-width: 1200px; margin: 0 auto; }
.page-toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; flex-wrap: wrap; gap: 12px; }
.toolbar-left { display: flex; gap: 10px; flex-wrap: wrap; }
.filter-select { width: 130px; }
.course-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 20px; }
.empty-state { grid-column: 1 / -1; text-align: center; padding: 80px 0; color: #909399; }
.empty-icon { font-size: 48px; display: block; margin-bottom: 12px; }
.course-card { background: #fff; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 12px rgba(0,0,0,.06); transition: box-shadow .3s, transform .2s; display: flex; flex-direction: column; border: 1px solid #ebeef5; }
.course-card:hover { box-shadow: 0 6px 24px rgba(0,0,0,.1); transform: translateY(-2px); }
.card-cover { height: 100px; display: flex; align-items: flex-start; justify-content: space-between; padding: 12px 16px; position: relative; }
.cover-direction { color: #fff; font-size: 13px; background: rgba(255,255,255,.2); padding: 2px 10px; border-radius: 10px; }
.cover-status { position: absolute; right: 12px; top: 12px; }
.card-body { padding: 14px 16px; flex: 1; }
.card-title { font-size: 16px; font-weight: 600; margin: 0 0 6px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.card-desc { font-size: 13px; color: #909399; margin: 0 0 10px; line-height: 1.5; min-height: 38px; }
.card-meta { display: flex; gap: 14px; font-size: 12px; color: #909399; }
.card-tags { margin-top: 8px; display: flex; gap: 4px; flex-wrap: wrap; }
.card-actions { padding: 0 16px 14px; display: flex; gap: 4px; border-top: 1px solid #f0f0f0; padding-top: 10px; }
.pagination-wrap { margin-top: 24px; display: flex; justify-content: center; }

/* 章节编辑 */
.chapter-list { max-height: 480px; overflow-y: auto; }
.chapter-item { background: #f8f9fa; border-radius: 8px; padding: 12px; margin-bottom: 12px; }
.chapter-header { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
.chapter-index { font-weight: 600; font-size: 14px; white-space: nowrap; color: #409EFF; }
.chapter-title-input { flex: 1; }
.section-item { display: flex; align-items: center; gap: 8px; padding: 6px 0 6px 24px; }
.section-icon { font-size: 16px; width: 28px; text-align: center; }
</style>
