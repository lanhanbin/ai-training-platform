import apiClient from './index'
import type { LoginRequest, RegisterRequest, RefreshTokenRequest, TokenResponse, UserInfo, ApiResponse } from '@/types/auth'

// ==================== 认证 ====================
export const authApi = {
  login(data: LoginRequest): Promise<ApiResponse<TokenResponse>> {
    return apiClient.post('/api/auth/login', data)
  },
  register(data: RegisterRequest): Promise<ApiResponse<UserInfo>> {
    return apiClient.post('/api/auth/register', data)
  },
  refreshToken(refreshToken: string): Promise<ApiResponse<TokenResponse>> {
    return apiClient.post('/api/auth/refresh', { refreshToken })
  },
  logout(): Promise<ApiResponse<null>> {
    return apiClient.post('/api/auth/logout')
  },
  getMe(): Promise<ApiResponse<UserInfo>> {
    return apiClient.get('/api/auth/me')
  },
}

// ==================== 课程 ====================

export interface CourseListItem {
  id: number
  title: string
  description: string
  coverUrl: string
  creatorName: string
  aiXDirection: string
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  totalHours: number
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'
  tags: string[]
  chapterCount: number
  studentCount: number
  createdAt: string
}

export interface CourseDetail extends CourseListItem {
  creatorId: string
  courseType: string
  theoryHours: number
  labHours: number
  version: number
  copyFromId: number | null
  updatedAt: string
}

export interface ChapterItem {
  id: number
  courseId: number
  title: string
  description: string
  sortOrder: number
  theoryHours: number
  labHours: number
  sectionCount: number
  sections: SectionItem[]
  createdAt: string
}

export interface SectionItem {
  id: number
  chapterId: number
  title: string
  description: string
  sectionType: 'THEORY' | 'LAB' | 'QUIZ'
  sortOrder: number
  estimatedMinutes: number
  knowledgePoints: KnowledgePointItem[]
  createdAt: string
}

export interface KnowledgePointItem {
  id: number
  sectionId: number
  title: string
  contentType: 'VIDEO' | 'DOCUMENT' | 'INTERACTIVE' | 'MARKDOWN'
  contentUrl: string
  contentText: string
  durationSeconds: number
  sortOrder: number
  required: boolean
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
  totalPages: number
}

export interface CourseProgress {
  courseId: number
  courseTitle: string
  enrolled: boolean
  progressId?: number
  totalSections?: number
  completedSections?: number
  totalLabs?: number
  completedLabs?: number
  progressPct?: number
  totalScore?: number
  startedAt?: string
  lastAccessAt?: string
  completedAt?: string
}

export const courseApi = {
  // 搜索公开课程
  search(params?: any): Promise<ApiResponse<PageResult<CourseListItem>>> {
    return apiClient.get('/api/courses', { params })
  },
  // 已发布课程（学生浏览）
  published(params?: { keyword?: string; direction?: string; page?: number; size?: number }): Promise<ApiResponse<PageResult<CourseListItem>>> {
    return apiClient.get('/api/courses/published', { params })
  },
  // 我的课程（教师）
  myCourses(params?: { page?: number; size?: number }): Promise<ApiResponse<PageResult<CourseListItem>>> {
    return apiClient.get('/api/courses/my', { params })
  },
  // 课程详情
  detail(id: number): Promise<ApiResponse<CourseDetail>> {
    return apiClient.get(`/api/courses/${id}`)
  },
  // 创建课程
  create(data: { title: string; description?: string; coverUrl?: string; aiXDirection?: string; difficulty?: string; tags?: string[] }): Promise<ApiResponse<CourseDetail>> {
    return apiClient.post('/api/courses', data)
  },
  // 更新课程
  update(id: number, data: Partial<CourseDetail>): Promise<ApiResponse<CourseDetail>> {
    return apiClient.put(`/api/courses/${id}`, data)
  },
  // 删除课程
  delete(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/courses/${id}`)
  },
  // 发布课程
  publish(id: number): Promise<ApiResponse<CourseDetail>> {
    return apiClient.post(`/api/courses/${id}/publish`)
  },
  // 归档课程
  archive(id: number): Promise<ApiResponse<CourseDetail>> {
    return apiClient.post(`/api/courses/${id}/archive`)
  },
  // 回退到草稿
  revertDraft(id: number): Promise<ApiResponse<CourseDetail>> {
    return apiClient.post(`/api/courses/${id}/revert-draft`)
  },
  // 添加章节
  addChapter(courseId: number, data: { title: string; description?: string; sections?: any[] }): Promise<ApiResponse<ChapterItem>> {
    return apiClient.post(`/api/courses/${courseId}/chapters`, data)
  },
  // 更新章节
  updateChapter(courseId: number, chapterId: number, data: any): Promise<ApiResponse<ChapterItem>> {
    return apiClient.put(`/api/courses/${courseId}/chapters/${chapterId}`, data)
  },
  // 删除章节
  deleteChapter(courseId: number, chapterId: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/courses/${courseId}/chapters/${chapterId}`)
  },
  // 添加节
  addSection(courseId: number, chapterId: number, data: any): Promise<ApiResponse<SectionItem>> {
    return apiClient.post(`/api/courses/${courseId}/chapters/${chapterId}/sections`, data)
  },
  // 更新节
  updateSection(courseId: number, chapterId: number, sectionId: number, data: any): Promise<ApiResponse<SectionItem>> {
    return apiClient.put(`/api/courses/${courseId}/chapters/${chapterId}/sections/${sectionId}`, data)
  },
  // 删除节
  deleteSection(courseId: number, chapterId: number, sectionId: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/courses/${courseId}/chapters/${chapterId}/sections/${sectionId}`)
  },
}

// ==================== 学习进度 ====================
export const learningApi = {
  enroll(courseId: number): Promise<ApiResponse<CourseProgress>> {
    return apiClient.post(`/api/learning/enroll/${courseId}`)
  },
  unenroll(courseId: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/learning/unenroll/${courseId}`)
  },
  myProgress(): Promise<ApiResponse<CourseProgress[]>> {
    return apiClient.get('/api/learning/progress')
  },
  courseProgress(courseId: number): Promise<ApiResponse<CourseProgress>> {
    return apiClient.get(`/api/learning/progress/${courseId}`)
  },
  touch(courseId: number): Promise<ApiResponse<null>> {
    return apiClient.post(`/api/learning/touch/${courseId}`)
  },
  completeSection(courseId: number): Promise<ApiResponse<null>> {
    return apiClient.post(`/api/learning/complete-section/${courseId}`)
  },
}

// ==================== 实验 ====================

export interface ExperimentItem {
  id: number
  title: string
  description: string
  module: string
  labType: 'ZERO_CODE' | 'LOW_CODE'
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  estimatedMinutes: number
  experimentImage: string
  guideContent: string
  defaultParams: Record<string, any>
  gpuRequired: boolean
  gpuMemoryMb: number
  cpuCores: number
  memoryMb: number
  storageMb: number
  timeoutSeconds: number
  maxRetries: number
  status: number
  params: ParamItem[]
  evalRules: EvalRuleItem[]
  reportTemplate: ReportTemplateItem | null
  createdAt: string
  updatedAt: string
}

export interface ParamItem {
  id: number
  paramKey: string
  paramLabel: string
  paramType: 'SLIDER' | 'DROPDOWN' | 'TOGGLE' | 'INPUT' | 'UPLOAD'
  defaultValue: string
  minValue: string
  maxValue: string
  step: string
  options: string
  unit: string
  description: string
  sortOrder: number
}

export interface EvalRuleItem {
  id: number
  ruleName: string
  ruleType: string
  weight: number
  config: Record<string, any>
  sortOrder: number
}

export interface ReportTemplateItem {
  id: number
  title: string
  templateText: string
  requiredSections: string[]
}

export interface ExperimentInstanceItem {
  id: number
  experimentId: number
  experimentTitle: string
  userId: number
  courseId: number
  sectionId: number
  status: 'NOT_STARTED' | 'RUNNING' | 'PAUSED' | 'COMPLETED' | 'TIMEOUT' | 'ERROR'
  containerId: string
  containerIp: string
  containerPort: number
  accessUrl: string
  gpuNode: string
  gpuVendor: string
  currentParams: Record<string, any>
  startedAt: string
  completedAt: string
  timeSpent: number
  retryCount: number
  score: number
  aiFeedback: string
  createdAt: string
}

export interface ExperimentReportItem {
  id: number
  instanceId: number
  experimentId: number
  experimentTitle: string
  userId: number
  content: string
  screenshotUrls: string[]
  attachmentUrls: string[]
  wordCount: number
  status: 'DRAFT' | 'SUBMITTED' | 'GRADED'
  submittedAt: string
  createdAt: string
}

export interface DatasetItem {
  id: number
  name: string
  description: string
  datasetType: 'IMAGE' | 'TEXT' | 'TABULAR' | 'AUDIO' | 'VIDEO'
  storagePath: string
  fileCount: number
  totalSizeMb: number
  uploaderId: number
  experimentId: number
  visibility: 'PRIVATE' | 'COURSE' | 'PUBLIC'
  tags: string[]
  status: number
  createdAt: string
}

export const labApi = {
  // 实验管理
  list(params?: { keyword?: string; module?: string; labType?: string; difficulty?: string; page?: number; pageSize?: number }): Promise<ApiResponse<PageResult<ExperimentItem>>> {
    return apiClient.get('/api/labs/experiments', { params })
  },
  getBySection(sectionId: number): Promise<ApiResponse<ExperimentItem[]>> {
    return apiClient.get(`/api/labs/experiments/section/${sectionId}`)
  },
  getDetail(id: number): Promise<ApiResponse<ExperimentItem>> {
    return apiClient.get(`/api/labs/experiments/${id}`)
  },
  create(data: any): Promise<ApiResponse<ExperimentItem>> {
    return apiClient.post('/api/labs/experiments', data)
  },
  update(id: number, data: any): Promise<ApiResponse<ExperimentItem>> {
    return apiClient.put(`/api/labs/experiments/${id}`, data)
  },
  deleteExperiment(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/labs/experiments/${id}`)
  },

  // 实验实例
  startExperiment(experimentId: number, data: { courseId: number; sectionId?: number; params?: Record<string, any> }): Promise<ApiResponse<ExperimentInstanceItem>> {
    return apiClient.post(`/api/labs/instances/start/${experimentId}`, data)
  },
  stopInstance(instanceId: number): Promise<ApiResponse<ExperimentInstanceItem>> {
    return apiClient.post(`/api/labs/instances/${instanceId}/stop`)
  },
  pauseInstance(instanceId: number): Promise<ApiResponse<null>> {
    return apiClient.post(`/api/labs/instances/${instanceId}/pause`)
  },
  resumeInstance(instanceId: number): Promise<ApiResponse<ExperimentInstanceItem>> {
    return apiClient.post(`/api/labs/instances/${instanceId}/resume`)
  },
  getInstanceStatus(instanceId: number): Promise<ApiResponse<ExperimentInstanceItem>> {
    return apiClient.get(`/api/labs/instances/${instanceId}`)
  },
  getMyInstances(params?: { page?: number; pageSize?: number }): Promise<ApiResponse<ExperimentInstanceItem[]>> {
    return apiClient.get('/api/labs/instances/my', { params })
  },
  getCourseInstances(courseId: number): Promise<ApiResponse<ExperimentInstanceItem[]>> {
    return apiClient.get(`/api/labs/instances/my/course/${courseId}`)
  },

  // 实验报告
  getReport(instanceId: number): Promise<ApiResponse<ExperimentReportItem>> {
    return apiClient.get(`/api/labs/reports/instance/${instanceId}`)
  },
  saveReport(instanceId: number, data: { content: string; screenshotUrls?: string[]; attachmentUrls?: string[] }): Promise<ApiResponse<ExperimentReportItem>> {
    return apiClient.post(`/api/labs/reports/instance/${instanceId}`, data)
  },
  submitReport(instanceId: number): Promise<ApiResponse<ExperimentReportItem>> {
    return apiClient.post(`/api/labs/reports/instance/${instanceId}/submit`)
  },
  getMyReports(): Promise<ApiResponse<ExperimentReportItem[]>> {
    return apiClient.get('/api/labs/reports/my')
  },

  // 数据集
  listDatasets(params?: { keyword?: string; datasetType?: string; page?: number; pageSize?: number }): Promise<ApiResponse<PageResult<DatasetItem>>> {
    return apiClient.get('/api/labs/datasets', { params })
  },
  getExperimentDatasets(experimentId: number): Promise<ApiResponse<DatasetItem[]>> {
    return apiClient.get(`/api/labs/datasets/experiment/${experimentId}`)
  },
}

// ==================== AI 对话 ====================

export interface ChatSession {
  id: number
  userId: number
  title: string
  modelIds: number[]
  sessionType: string
  experimentInstanceId: number | null
  totalMessages: number
  totalTokens: number
  status: string
  createdAt: string
  updatedAt: string
}

export interface ChatMessage {
  id: number
  sessionId: number
  role: 'USER' | 'ASSISTANT' | 'SYSTEM'
  modelId: number | null
  content: string
  tokenCount: number
  responseTimeMs: number | null
  reasoningContent: string | null
  metadata: Record<string, any>
  createdAt: string
}

export interface SessionDetail extends ChatSession {
  messages: ChatMessage[]
}

export interface AiModel {
  id: number
  modelName: string
  displayName: string
  vendor: string
  modelSize: string
  status: string
  supportedTasks: string[]
  gpuRequired: boolean
  endpointUrl: string
}

export interface PromptTemplate {
  id: number
  creatorId: number
  templateName: string
  category: string
  systemPrompt: string
  userPromptTemplate: string
  variables: { name: string; type: string; default: string; options: string[] }[]
  modelRestriction: any
  tags: string[]
  useCount: number
  avgRating: number
  visibility: string
  status: number
  createdAt: string
  updatedAt: string
}

export const aiApi = {
  // 对话推理（SSE流式）
  chat(data: { model: string; messages: any[]; session_id?: number }) {
    return apiClient.post('/api/ai/chat', data, { responseType: 'stream' })
  },
  chatParallel(data: { models: string[]; messages: any[]; session_id?: number }) {
    return apiClient.post('/api/ai/chat/parallel', data, { responseType: 'stream' })
  },

  // 会话管理
  createSession(data: { title?: string; model_ids?: number[]; session_type?: string }): Promise<ApiResponse<ChatSession>> {
    return apiClient.post('/api/ai/sessions', data)
  },
  listSessions(params?: { session_type?: string; page?: number; size?: number }): Promise<ApiResponse<ChatSession[]>> {
    return apiClient.get('/api/ai/sessions', { params })
  },
  getSession(sessionId: number): Promise<ApiResponse<SessionDetail>> {
    return apiClient.get(`/api/ai/sessions/${sessionId}`)
  },
  updateSession(sessionId: number, data: { title?: string; status?: string }): Promise<ApiResponse<ChatSession>> {
    return apiClient.put(`/api/ai/sessions/${sessionId}`, data)
  },
  deleteSession(sessionId: number): Promise<ApiResponse<{ ok: boolean }>> {
    return apiClient.delete(`/api/ai/sessions/${sessionId}`)
  },
  getMessages(sessionId: number, params?: { before_id?: number; limit?: number }): Promise<ApiResponse<ChatMessage[]>> {
    return apiClient.get(`/api/ai/sessions/${sessionId}/messages`, { params })
  },

  // AI 助教
  assistant(query: string, context?: Record<string, any>): Promise<ApiResponse<{ sessionId: number; response: string; suggestions: string[] }>> {
    return apiClient.post('/api/ai/assistant', { query, context })
  },
  getQuickQuestions(): Promise<ApiResponse<{ question: string }[]>> {
    return apiClient.get('/api/ai/assistant/quick-questions')
  },

  // 模型管理
  listModels(): Promise<ApiResponse<AiModel[]>> {
    return apiClient.get('/api/ai/models')
  },

  // Prompt 模板
  listPrompts(params?: { category?: string; keyword?: string }): Promise<ApiResponse<PromptTemplate[]>> {
    return apiClient.get('/api/ai/prompts', { params })
  },
  getPrompt(id: number): Promise<ApiResponse<PromptTemplate>> {
    return apiClient.get(`/api/ai/prompts/${id}`)
  },
  createPrompt(data: any): Promise<ApiResponse<PromptTemplate>> {
    return apiClient.post('/api/ai/prompts', data)
  },
  updatePrompt(id: number, data: any): Promise<ApiResponse<PromptTemplate>> {
    return apiClient.put(`/api/ai/prompts/${id}`, data)
  },
  deletePrompt(id: number): Promise<ApiResponse<{ ok: boolean }>> {
    return apiClient.delete(`/api/ai/prompts/${id}`)
  },
  renderPrompt(data: { templateId: number; variables: Record<string, any> }): Promise<ApiResponse<any>> {
    return apiClient.post('/api/ai/prompts/render', data)
  },
}

// ==================== 评测 ====================

// 代码评测
export interface TestCase {
  input: string
  expected: string
  match: 'exact' | 'contains'
}

export interface CodeEvalResult {
  passed: boolean
  score: number
  totalTests: number
  passedTests: number
  details: Array<{
    passed: boolean
    output: string
    expected: string
    error: string
    durationMs: number
  }>
  executionTimeMs: number
}

export interface CodeEvalHistory {
  id: number
  sourceCode: string
  language: string
  testResults: any[]
  passedCount: number
  totalCount: number
  score: number
  errorMessage: string
  executionTimeMs: number
  attempt: number
  status: string
  createdAt: string
}

// AI 批改
export interface DimensionScore {
  dim: string
  score: number
  comment: string
}

export interface AiGradingResult {
  targetType: string
  targetId: number
  score: number
  dimensions: DimensionScore[]
  feedback: string
  confidence: number
  aiGraded: boolean
}

export interface SimilarReport {
  reportId: number
  userId: number
  similarity: number
  overlapCount: number
  isPlagiarism: boolean
}

// 成绩
export interface GradeRecord {
  id: number
  userId: number
  courseId: number
  classId: number | null
  category: string
  sourceId: number
  sourceTitle: string
  score: number
  maxScore: number
  weight: number
  aiGraded: boolean
  comment: string
  studentName: string
  gradedAt: string
}

export interface GradeSummary {
  studentCount: number
  mean: number
  median: number
  passRate: number
  distribution: Record<string, number>
}

export interface FinalGrade {
  userId: number
  courseId: number
  totalScore: number
  gradeLetter: string
  rankInClass: number
  totalStudents: number
  experimentAvg: number
  assignmentAvg: number
  examScore: number | null
  studentName: string
  username: string
  calculatedAt: string
}

// 学情分析
export interface KnowledgeMastery {
  kpId: number
  kpName: string
  masteryLevel: number
  dataSources: Array<{ type: string; score: number }>
  lastUpdated: string
}

export interface BehaviorSummary {
  totalOnlineHours: number
  totalInteractions: number
  totalExperiments: number
  totalQuestions: number
  avgDailyMinutes: number
  experimentCompletionRate: string
}

export interface BehaviorRecord {
  userId: number
  daysTracked: number
  summary: BehaviorSummary
  daily: Array<{
    date: string
    onlineMinutes: number
    interactions: number
    questions: number
    experiments: number
    logins: number
  }>
}

export interface LearningAlert {
  id: number
  userId: number
  courseId: number
  alertType: string
  alertLevel: string
  alertDetail: Record<string, any>
  isResolved: boolean
  studentName: string
  username: string
  createdAt: string
}

export interface StudentRisk {
  userId: number
  courseId: number
  riskLevel: 'low' | 'warning' | 'critical'
  openAlerts: number
  recentScores: number[]
  avgRecentScore: number | null
  behaviorSummary: BehaviorSummary
}

export const evalApi = {
  // ========== 代码评测 ==========
  submitCode(data: {
    code: string
    language: string
    experimentInstanceId: number
    testCases: TestCase[]
  }): Promise<ApiResponse<CodeEvalResult>> {
    return apiClient.post('/api/eval/code', data)
  },
  getCodeHistory(instanceId: number, limit?: number): Promise<ApiResponse<{ items: CodeEvalHistory[]; total: number }>> {
    return apiClient.get(`/api/eval/code/history/${instanceId}`, { params: { limit } })
  },
  getCodeSummary(instanceId: number): Promise<ApiResponse<{ attempts: number; completed: number; bestScore: number; avgScore: number }>> {
    return apiClient.get(`/api/eval/code/summary/${instanceId}`)
  },

  // ========== AI 批改 ==========
  aiGradeReport(data: { targetType: string; targetId: number; content: string; title?: string }): Promise<ApiResponse<AiGradingResult>> {
    return apiClient.post('/api/eval/report', data)
  },
  getGradingRecord(targetType: string, targetId: number): Promise<ApiResponse<{ found: boolean; record?: any }>> {
    return apiClient.get('/api/eval/report/grading', { params: { targetType, targetId } })
  },
  adjustGrading(gradingId: number, data: { humanScore: number; humanComment: string }): Promise<ApiResponse<{ id: number; adjusted: boolean }>> {
    return apiClient.put(`/api/eval/report/grading/${gradingId}/adjust`, data)
  },
  checkSimilarity(reportId: number): Promise<ApiResponse<{ reportId: number; similarReports: SimilarReport[]; plagiarismCount: number; totalChecked: number }>> {
    return apiClient.get(`/api/eval/report/similarity/${reportId}`)
  },

  // ========== 成绩 ==========
  submitGrade(data: {
    userId: number
    courseId: number
    category: string
    sourceId: number
    score: number
    maxScore?: number
    weight?: number
    sourceTitle?: string
    comment?: string
    aiGraded?: boolean
  }): Promise<ApiResponse<{ recorded: boolean }>> {
    return apiClient.post('/api/eval/grades', data)
  },
  batchSubmitGrades(grades: any[]): Promise<ApiResponse<{ success: number; failed: number }>> {
    return apiClient.post('/api/eval/grades/batch', { grades })
  },
  getGrades(params?: { userId?: number; courseId?: number; classId?: number; category?: string }): Promise<ApiResponse<{ items: GradeRecord[]; total: number }>> {
    return apiClient.get('/api/eval/grades', { params })
  },
  getCourseGrades(courseId: number, classId?: number, category?: string): Promise<ApiResponse<{ items: GradeRecord[]; total: number }>> {
    return apiClient.get(`/api/eval/grades/course/${courseId}`, { params: { classId, category } })
  },
  getGradeSummary(courseId: number, classId?: number): Promise<ApiResponse<GradeSummary>> {
    return apiClient.get(`/api/eval/grades/course/${courseId}/summary`, { params: { classId } })
  },

  // ========== 总评 ==========
  calcFinalGrade(userId: number, courseId: number, classId?: number): Promise<ApiResponse<FinalGrade>> {
    return apiClient.post('/api/eval/grades/final', { userId, courseId, classId })
  },
  getFinalGrades(courseId: number, classId?: number): Promise<ApiResponse<{ items: FinalGrade[]; total: number }>> {
    return apiClient.get(`/api/eval/grades/final/course/${courseId}`, { params: { classId } })
  },
  exportGrades(courseId: number, classId?: number): Promise<Blob> {
    return apiClient.get(`/api/eval/grades/export/${courseId}`, { params: { classId }, responseType: 'blob' })
  },

  // ========== 学情分析 ==========
  getKnowledgeMatrix(userId: number, courseId?: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/eval/analytics/knowledge/${userId}`, { params: { courseId } })
  },
  updateKnowledge(data: { userId: number; kpId: number; sourceType: string; score: number }): Promise<ApiResponse<any>> {
    return apiClient.put('/api/eval/analytics/knowledge', data)
  },
  getCourseKnowledgeSummary(courseId: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/eval/analytics/knowledge/course/${courseId}`)
  },

  getBehavior(userId: number, courseId?: number, days?: number): Promise<ApiResponse<BehaviorRecord>> {
    return apiClient.get(`/api/eval/analytics/behavior/${userId}`, { params: { courseId, days } })
  },
  recordBehavior(data: { userId: number; courseId: number; onlineMinutes?: number; interactions?: number; questions?: number; experiments?: number; logins?: number }): Promise<ApiResponse<{ recorded: boolean }>> {
    return apiClient.post('/api/eval/analytics/behavior', data)
  },
  getCourseBehaviorSummary(courseId: number, days?: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/eval/analytics/behavior/course/${courseId}`, { params: { days } })
  },

  getAlerts(params?: { courseId?: number; alertLevel?: string; resolved?: boolean }): Promise<ApiResponse<{ items: LearningAlert[]; total: number; unresolved: number }>> {
    return apiClient.get('/api/eval/analytics/alerts', { params })
  },
  generateAlerts(courseId: number): Promise<ApiResponse<{ alertsCreated: number }>> {
    return apiClient.post(`/api/eval/analytics/alerts/generate/${courseId}`)
  },
  resolveAlert(alertId: number): Promise<ApiResponse<{ resolved: boolean }>> {
    return apiClient.put(`/api/eval/analytics/alerts/${alertId}/resolve`)
  },
  getStudentRisk(userId: number, courseId: number): Promise<ApiResponse<StudentRisk>> {
    return apiClient.get(`/api/eval/analytics/risk/${userId}`, { params: { courseId } })
  },
  getDashboard(userId?: number, courseId?: number): Promise<ApiResponse<any>> {
    return apiClient.get('/api/eval/analytics', { params: { userId, courseId } })
  },
}

// ==================== GPU 管理 (管理员) ====================
export interface GpuNode {
  id: number
  nodeName: string
  hostIp: string
  gpuVendor: string
  gpuModel: string
  gpuCount: number
  totalMemoryGb: number
  driverVersion?: string
  cudaVersion?: string
  status: 'ONLINE' | 'OFFLINE' | 'MAINTENANCE' | 'ERROR'
  rackLocation?: string
  lastHeartbeat?: string
  createdAt?: string
  updatedAt?: string
}

export interface GpuMetric {
  id: number
  nodeId: number
  gpuIndex: number
  utilizationPct: number
  memoryUsedMb: number
  memoryTotalMb: number
  temperatureC: number
  powerWatt: number
  processesCount: number
  errorCount: number
  recordedAt: string
}

export interface GpuNodeWithMetrics extends GpuNode {
  metrics: GpuMetric[]
  failureCount: number
}

export interface GpuPoolOverview {
  totalNodes: number
  onlineNodes: number
  offlineNodes: number
  errorNodes: number
  byVendor: Array<{ vendor: string; count: number }>
  unresolvedFailures: number
}

export const gpuApi = {
  overview(): Promise<ApiResponse<GpuPoolOverview>> {
    return apiClient.get('/api/admin/gpu/overview')
  },
  nodeList(): Promise<ApiResponse<GpuNode[]>> {
    return apiClient.get('/api/admin/gpu/nodes')
  },
  nodesWithMetrics(): Promise<ApiResponse<GpuNodeWithMetrics[]>> {
    return apiClient.get('/api/admin/gpu/nodes-with-metrics')
  },
  register(data: Partial<GpuNode>): Promise<ApiResponse<GpuNode>> {
    return apiClient.post('/api/admin/gpu/nodes', data)
  },
  update(id: number, data: Partial<GpuNode>): Promise<ApiResponse<GpuNode>> {
    return apiClient.put(`/api/admin/gpu/nodes/${id}`, data)
  },
  delete(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/gpu/nodes/${id}`)
  },
  heartbeat(id: number): Promise<ApiResponse<null>> {
    return apiClient.post(`/api/admin/gpu/nodes/${id}/heartbeat`)
  },
  getMetrics(id: number, minutes?: number): Promise<ApiResponse<GpuMetric[]>> {
    return apiClient.get(`/api/admin/gpu/nodes/${id}/metrics`, { params: { minutes: minutes || 5 } })
  },
  getLatestMetrics(id: number): Promise<ApiResponse<GpuMetric[]>> {
    return apiClient.get(`/api/admin/gpu/nodes/${id}/metrics/latest`)
  },
  health(): Promise<ApiResponse<{ status: string; onlineNodes: number; totalNodes: number }>> {
    return apiClient.get('/api/admin/gpu/health')
  },
}

// ==================== 管理后台 (管理员) ====================

// --- 用户管理 ---
export interface AdminUser {
  id: string
  username: string
  realName: string
  role: string
  email?: string
  phone?: string
  avatarUrl?: string
  institutionId?: string
  departmentId?: string
  majorId?: string
  studentNo?: string
  teacherNo?: string
  className?: string
  grade?: string
  status: number
  source: string
  lastLoginAt?: string
  lastLoginIp?: string
  passwordUpdatedAt?: string
  createdAt?: string
  updatedAt?: string
}

export const adminApi = {
  // Dashboard
  getDashboard(): Promise<ApiResponse<any>> {
    return apiClient.get('/api/admin/dashboard')
  },
  getHealth(): Promise<ApiResponse<{ timestamp: string; database: string; gpuNodesOnline: number; unhandledAlerts: number }>> {
    return apiClient.get('/api/admin/dashboard/health')
  },

  // 用户管理
  listUsers(params?: { page?: number; size?: number; sortBy?: string; sortDir?: string }): Promise<ApiResponse<{ content: AdminUser[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/users', { params })
  },
  getUser(id: string): Promise<ApiResponse<AdminUser>> {
    return apiClient.get(`/api/admin/users/${id}`)
  },
  searchUser(username: string): Promise<ApiResponse<AdminUser>> {
    return apiClient.get('/api/admin/users/search', { params: { username } })
  },
  createUser(data: Partial<AdminUser>): Promise<ApiResponse<AdminUser>> {
    return apiClient.post('/api/admin/users', data)
  },
  updateUser(id: string, data: Record<string, any>): Promise<ApiResponse<AdminUser>> {
    return apiClient.put(`/api/admin/users/${id}`, data)
  },
  updateUserRole(id: string, role: string): Promise<ApiResponse<AdminUser>> {
    return apiClient.put(`/api/admin/users/${id}/role`, { role })
  },
  updateUserStatus(id: string, status: number): Promise<ApiResponse<AdminUser>> {
    return apiClient.put(`/api/admin/users/${id}/status`, { status })
  },
  resetPassword(id: string, password: string): Promise<ApiResponse<null>> {
    return apiClient.put(`/api/admin/users/${id}/reset-password`, { password })
  },
  deleteUser(id: string): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/users/${id}`)
  },

  // 审计日志
  getAuditLogs(params?: {
    userId?: number; username?: string; module?: string; action?: string;
    result?: string; startTime?: string; endTime?: string; page?: number; size?: number
  }): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/audit/logs', { params })
  },
  getAuditLogDetail(id: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/admin/audit/logs/${id}`)
  },
  getAuditStats(days?: number): Promise<ApiResponse<any>> {
    return apiClient.get('/api/admin/audit/stats', { params: { days: days || 7 } })
  },

  // 安全告警
  getSecurityAlerts(params?: {
    userId?: number; alertType?: string; severity?: string; isHandled?: boolean;
    startTime?: string; endTime?: string; page?: number; size?: number
  }): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/security/alerts', { params })
  },
  getUnhandledAlerts(page?: number, size?: number): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/security/alerts/unhandled', { params: { page: page || 0, size: size || 20 } })
  },
  getSecurityAlertDetail(id: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/admin/security/alerts/${id}`)
  },
  handleAlert(id: number): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/security/alerts/${id}/handle`)
  },
  getSecurityStats(): Promise<ApiResponse<any>> {
    return apiClient.get('/api/admin/security/stats')
  },

  // 学期归档
  listArchives(params?: { semesterId?: number; page?: number; size?: number }): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/archive', { params })
  },
  getArchive(id: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/admin/archive/${id}`)
  },
  getArchivesByCourse(courseId: number): Promise<ApiResponse<any[]>> {
    return apiClient.get(`/api/admin/archive/course/${courseId}`)
  },
  createArchive(data: any): Promise<ApiResponse<any>> {
    return apiClient.post('/api/admin/archive', data)
  },
  deleteArchive(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/archive/${id}`)
  },
  // 归档策略
  listArchivePolicies(): Promise<ApiResponse<any[]>> {
    return apiClient.get('/api/admin/archive/policies')
  },
  createArchivePolicy(data: any): Promise<ApiResponse<any>> {
    return apiClient.post('/api/admin/archive/policies', data)
  },
  updateArchivePolicy(id: number, data: any): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/archive/policies/${id}`, data)
  },
  toggleArchivePolicy(id: number): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/archive/policies/${id}/toggle`)
  },
  deleteArchivePolicy(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/archive/policies/${id}`)
  },

  // 数据备份
  listBackups(params?: {
    backupType?: string; status?: string; startTime?: string; endTime?: string; page?: number; size?: number
  }): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/backup', { params })
  },
  getBackup(id: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/admin/backup/${id}`)
  },
  createBackup(data: any): Promise<ApiResponse<any>> {
    return apiClient.post('/api/admin/backup', data)
  },
  updateBackupStatus(id: number, data: { status?: string; errorMessage?: string; filePath?: string; fileSizeMb?: number }): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/backup/${id}/status`, data)
  },
  deleteBackup(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/backup/${id}`)
  },

  // 系统升级
  listUpgrades(params?: { page?: number; size?: number }): Promise<ApiResponse<{ content: any[]; totalElements: number; totalPages: number }>> {
    return apiClient.get('/api/admin/upgrade', { params })
  },
  getUpgradeDetail(id: number): Promise<ApiResponse<any>> {
    return apiClient.get(`/api/admin/upgrade/${id}`)
  },
  createUpgrade(data: any): Promise<ApiResponse<any>> {
    return apiClient.post('/api/admin/upgrade', data)
  },
  startUpgrade(id: number): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/upgrade/${id}/start`)
  },
  completeUpgrade(id: number, durationMinutes?: number): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/upgrade/${id}/complete`, { durationMinutes: durationMinutes || 0 })
  },
  rollbackUpgrade(id: number): Promise<ApiResponse<any>> {
    return apiClient.put(`/api/admin/upgrade/${id}/rollback`)
  },
  deleteUpgrade(id: number): Promise<ApiResponse<null>> {
    return apiClient.delete(`/api/admin/upgrade/${id}`)
  },
}
