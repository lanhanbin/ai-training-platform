// ============================================================
// 认证相关 TypeScript 类型定义
// 与后端 com.aitp.shared.dto 保持一致
// ============================================================

/** 后端角色（大写） */
export type BackendRole = 'SUPER_ADMIN' | 'ADMIN' | 'ACADEMIC_AFFAIRS' | 'TEACHER' | 'STUDENT'

/** 前端角色（小写） */
export type FrontendRole = 'super_admin' | 'admin' | 'academic_affairs' | 'teacher' | 'student'

/** 前端登录页面使用的角色 */
export type LoginRole = 'student' | 'teacher' | 'admin'

/** 角色映射：前端 ↔ 后端 */
export const RoleMapping: Record<LoginRole, BackendRole> = {
  student: 'STUDENT',
  teacher: 'TEACHER',
  admin: 'SUPER_ADMIN',
}

/** 用户信息 */
export interface UserInfo {
  id: string
  username: string
  realName: string
  role: BackendRole
  roleFrontend: string
  email?: string
  phone?: string
  avatarUrl?: string
  institutionId?: string
  studentNo?: string
  teacherNo?: string
  className?: string
  permissions: string[]
}

/** 登录请求 */
export interface LoginRequest {
  username: string
  password: string
  role?: string
}

/** 注册请求 */
export interface RegisterRequest {
  username: string
  password: string
  realName: string
  role?: string
  email?: string
  phone?: string
  inviteCode?: string
}

/** 令牌响应 */
export interface TokenResponse {
  accessToken: string
  refreshToken: string
  accessTokenExpiresAt: number
  refreshTokenExpiresAt: number
  tokenType: string
  user: UserInfo
}

/** 刷新令牌请求 */
export interface RefreshTokenRequest {
  refreshToken: string
}

/** 通用 API 响应 */
export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
  timestamp: number
}
