import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { STORAGE_KEYS } from '@/api/index'
import { ElMessage } from 'element-plus'

// 布局组件（懒加载）
const MainLayout = () => import('@/components/layout/MainLayout.vue')
const LoginPage = () => import('@/views/LoginPage.vue')

// 学生端页面
const StudentDashboard = () => import('@/views/student/Dashboard.vue')
const CourseCenter = () => import('@/views/student/CourseCenter.vue')
const ZeroCodeLab = () => import('@/views/student/ZeroCodeLab.vue')
const LowCodeLab = () => import('@/views/student/LowCodeLab.vue')
const AiChat = () => import('@/views/student/AiChat.vue')
const ModelCompare = () => import('@/views/student/ModelCompare.vue')
const PlaygroundExperiment = () => import('@/views/student/PlaygroundExperiment.vue')
const AssignmentView = () => import('@/views/student/AssignmentView.vue')
const GradeProgress = () => import('@/views/student/GradeProgress.vue')

// 教师端页面
const TeacherDashboard = () => import('@/views/teacher/Dashboard.vue')
const CourseManage = () => import('@/views/teacher/CourseManage.vue')
const TemplateMarket = () => import('@/views/teacher/TemplateMarket.vue')
const ResourceManage = () => import('@/views/teacher/ResourceManage.vue')
const ClassManage = () => import('@/views/teacher/ClassManage.vue')
const ClassMonitor = () => import('@/views/teacher/ClassMonitor.vue')
const AssignmentReview = () => import('@/views/teacher/AssignmentReview.vue')
const ExamManage = () => import('@/views/teacher/ExamManage.vue')
const ScoreAnalysis = () => import('@/views/teacher/ScoreAnalysis.vue')
const CourseIteration = () => import('@/views/teacher/CourseIteration.vue')
const TeacherLab = () => import('@/views/teacher/LabManage.vue')

// 管理员端页面
const AdminDashboard = () => import('@/views/admin/Dashboard.vue')
const GpuResourcePool = () => import('@/views/admin/GpuResourcePool.vue')
const ModelManage = () => import('@/views/admin/ModelManage.vue')
const DeployWizard = () => import('@/views/admin/DeployWizard.vue')
const SystemConfig = () => import('@/views/admin/SystemConfig.vue')
const UserManage = () => import('@/views/admin/UserManage.vue')
const SemesterArchive = () => import('@/views/admin/SemesterArchive.vue')
const ContentAudit = () => import('@/views/admin/ContentAudit.vue')
const SecurityAudit = () => import('@/views/admin/SecurityAudit.vue')
const SystemUpgrade = () => import('@/views/admin/SystemUpgrade.vue')
const DataBackup = () => import('@/views/admin/DataBackup.vue')

// ============================================================
// 路由配置
// ============================================================
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: LoginPage,
    meta: { title: '登录', requiresAuth: false },
  },
  {
    path: '/',
    component: MainLayout,
    redirect: '/student/dashboard',
    children: [
      // ===== 学生端 =====
      { path: 'student/dashboard', name: 'StudentDashboard', component: StudentDashboard, meta: { title: '学习首页', role: 'student' } },
      { path: 'student/courses', name: 'CourseCenter', component: CourseCenter, meta: { title: '课程中心', role: 'student' } },
      { path: 'student/lab/zero-code', name: 'ZeroCodeLab', component: ZeroCodeLab, meta: { title: '零代码实验', role: 'student' } },
      { path: 'student/lab/low-code', name: 'LowCodeLab', component: LowCodeLab, meta: { title: '低代码实验', role: 'student' } },
      { path: 'student/lab/playground', name: 'PlaygroundExperiment', component: PlaygroundExperiment, meta: { title: '游乐场实验', role: 'student' } },
      { path: 'student/model-compare', name: 'ModelCompare', component: ModelCompare, meta: { title: '多模型对比', role: 'student' } },
      { path: 'student/ai-chat', name: 'AiChat', component: AiChat, meta: { title: 'AI 对话', role: 'student' } },
      { path: 'student/assignments', name: 'AssignmentView', component: AssignmentView, meta: { title: '我的作业', role: 'student' } },
      { path: 'student/grades', name: 'GradeProgress', component: GradeProgress, meta: { title: '成绩进度', role: 'student' } },

      // ===== 教师端 =====
      { path: 'teacher/dashboard', name: 'TeacherDashboard', component: TeacherDashboard, meta: { title: '教学首页', role: 'teacher' } },
      { path: 'teacher/courses', name: 'CourseManage', component: CourseManage, meta: { title: '我的课程', role: 'teacher' } },
      { path: 'teacher/templates', name: 'TemplateMarket', component: TemplateMarket, meta: { title: '课程模板', role: 'teacher' } },
      { path: 'teacher/resources', name: 'ResourceManage', component: ResourceManage, meta: { title: '教学资源', role: 'teacher' } },
      { path: 'teacher/classes', name: 'ClassManage', component: ClassManage, meta: { title: '班级管理', role: 'teacher' } },
      { path: 'teacher/monitor', name: 'ClassMonitor', component: ClassMonitor, meta: { title: '课堂监控', role: 'teacher' } },
      { path: 'teacher/review', name: 'AssignmentReview', component: AssignmentReview, meta: { title: '作业批改', role: 'teacher' } },
      { path: 'teacher/exams', name: 'ExamManage', component: ExamManage, meta: { title: '考试管理', role: 'teacher' } },
      { path: 'teacher/analysis', name: 'ScoreAnalysis', component: ScoreAnalysis, meta: { title: '成绩分析', role: 'teacher' } },
      { path: 'teacher/iteration', name: 'CourseIteration', component: CourseIteration, meta: { title: '课程迭代', role: 'teacher' } },
      { path: 'teacher/labs', name: 'TeacherLab', component: TeacherLab, meta: { title: '实验管理', role: 'teacher' } },

      // ===== 管理员端 =====
      { path: 'admin/dashboard', name: 'AdminDashboard', component: AdminDashboard, meta: { title: '运维总览', role: 'admin' } },
      { path: 'admin/gpu', name: 'GpuResourcePool', component: GpuResourcePool, meta: { title: 'GPU资源池', role: 'admin' } },
      { path: 'admin/models', name: 'ModelManage', component: ModelManage, meta: { title: '模型管理', role: 'admin' } },
      { path: 'admin/deploy', name: 'DeployWizard', component: DeployWizard, meta: { title: '部署向导', role: 'admin' } },
      { path: 'admin/config', name: 'SystemConfig', component: SystemConfig, meta: { title: '系统配置', role: 'admin' } },
      { path: 'admin/users', name: 'UserManage', component: UserManage, meta: { title: '用户管理', role: 'admin' } },
      { path: 'admin/archive', name: 'SemesterArchive', component: SemesterArchive, meta: { title: '学期归档', role: 'admin' } },
      { path: 'admin/content', name: 'ContentAudit', component: ContentAudit, meta: { title: '内容审核', role: 'admin' } },
      { path: 'admin/security', name: 'SecurityAudit', component: SecurityAudit, meta: { title: '安全审计', role: 'admin' } },
      { path: 'admin/upgrade', name: 'SystemUpgrade', component: SystemUpgrade, meta: { title: '系统升级', role: 'admin' } },
      { path: 'admin/backup', name: 'DataBackup', component: DataBackup, meta: { title: '数据备份', role: 'admin' } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/login' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// ============================================================
// 角色映射: 后端大写 → 前端路由 meta.role (小写)
// ============================================================
const ROLE_TO_FRONTEND: Record<string, string> = {
  SUPER_ADMIN: 'admin',
  ADMIN: 'admin',
  TEACHER: 'teacher',
  STUDENT: 'student',
  ACADEMIC_AFFAIRS: 'admin', // 教务管理员视为管理员
}

// ============================================================
// 路由守卫 — 认证 + 角色权限校验
// ============================================================
let firstNavigationDone = false

router.beforeEach(async (to, _from, next) => {
  document.title = `${to.meta.title || 'AI通识实训平台'} - AI通识实训平台`

  // 公开页面直接放行
  if (to.meta.requiresAuth === false) {
    next()
    return
  }

  const userStore = useUserStore()

  // 首次导航：尝试从 localStorage 恢复登录态
  if (!firstNavigationDone) {
    firstNavigationDone = true
    const hasToken = !!localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN)
    if (hasToken && !userStore.isLoggedIn) {
      try {
        const restored = await userStore.restore()
        if (!restored) {
          // restore 失败（Token 过期等），跳转登录
          next('/login')
          return
        }
      } catch {
        next('/login')
        return
      }
    }
  }

  // 未登录 → 登录页
  if (!userStore.isLoggedIn) {
    next('/login')
    return
  }

  // 角色权限校验
  const requiredRole = to.meta.role as string | undefined
  if (requiredRole) {
    const userFrontendRole = ROLE_TO_FRONTEND[userStore.currentRole || ''] || ''

    // SUPER_ADMIN / ADMIN 可以访问 admin 路由
    if (userFrontendRole === 'admin') {
      next()
      return
    }

    if (userFrontendRole !== requiredRole) {
      ElMessage.warning('您没有访问该页面的权限')
      // 跳转到对应角色的首页
      const dashboardMap: Record<string, string> = {
        student: '/student/dashboard',
        teacher: '/teacher/dashboard',
        admin: '/admin/dashboard',
      }
      next(dashboardMap[userFrontendRole] || '/login')
      return
    }
  }

  next()
})

export default router
