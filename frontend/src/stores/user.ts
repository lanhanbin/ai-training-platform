import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/endpoints'
import { STORAGE_KEYS } from '@/api/index'
import router from '@/router'
import type { UserInfo, BackendRole } from '@/types/auth'
import { RoleMapping, type LoginRole } from '@/types/auth'

// ============================================================
// User Store — 用户认证状态管理
// ============================================================

export const useUserStore = defineStore('user', () => {
  // ==================== State ====================
  const user = ref<UserInfo | null>(null)
  const isInitialized = ref(false)

  // ==================== Getters ====================
  const isLoggedIn = computed(() => !!user.value)
  const token = computed(() => localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN) || '')
  const currentRole = computed(() => user.value?.role || null)
  const permissions = computed(() => user.value?.permissions || [])
  const currentRoleFrontend = computed(() => user.value?.roleFrontend || '')

  // ==================== Actions ====================

  /** 登录 */
  async function login(username: string, password: string, role: LoginRole): Promise<void> {
    const backendRole = RoleMapping[role]
    const res = await authApi.login({ username, password, role: backendRole })

    if (res.code === 200 && res.data) {
      const { user: userInfo, accessToken, refreshToken } = res.data
      localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, accessToken)
      localStorage.setItem(STORAGE_KEYS.REFRESH_TOKEN, refreshToken)
      localStorage.setItem(STORAGE_KEYS.USER_INFO, JSON.stringify(userInfo))
      user.value = userInfo
    } else {
      throw new Error(res.message || '登录失败')
    }
  }

  /** 登出 */
  async function logout(): Promise<void> {
    try {
      await authApi.logout()
    } catch {
      // 即使服务端登出失败，也清理本地状态
    } finally {
      user.value = null
      localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN)
      localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN)
      localStorage.removeItem(STORAGE_KEYS.USER_INFO)
      router.push('/login')
    }
  }

  /** 从 localStorage 恢复登录态（用于页面刷新后） */
  async function restore(): Promise<boolean> {
    if (isInitialized.value) return isLoggedIn.value

    const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN)
    if (!token) {
      isInitialized.value = true
      return false
    }

    // 先从本地缓存恢复基本信息（快速渲染）
    const cached = localStorage.getItem(STORAGE_KEYS.USER_INFO)
    if (cached) {
      try {
        user.value = JSON.parse(cached)
      } catch {
        localStorage.removeItem(STORAGE_KEYS.USER_INFO)
      }
    }

    // 再从服务端获取最新信息（包括权限列表）
    try {
      const res = await authApi.getMe()
      if (res.code === 200 && res.data) {
        user.value = res.data
        localStorage.setItem(STORAGE_KEYS.USER_INFO, JSON.stringify(res.data))
        isInitialized.value = true
        return true
      }
    } catch {
      // Token 过期等异常，清理状态
      localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN)
      localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN)
      localStorage.removeItem(STORAGE_KEYS.USER_INFO)
      user.value = null
    }

    isInitialized.value = true
    return false
  }

  /** 检查是否拥有指定权限 */
  function hasPermission(permission: string): boolean {
    return permissions.value.includes(permission)
  }

  /** 检查是否拥有任一权限 */
  function hasAnyPermission(...perms: string[]): boolean {
    return perms.some((p) => permissions.value.includes(p))
  }

  /** 检查是否为指定角色（后端大写） */
  function hasRole(role: BackendRole): boolean {
    return user.value?.role === role
  }

  /** 是否为指定前端角色（小写） */
  function isFrontendRole(role: string): boolean {
    return currentRoleFrontend.value === role
  }

  return {
    // state
    user,
    isInitialized,
    // getters
    isLoggedIn,
    token,
    currentRole,
    permissions,
    currentRoleFrontend,
    // actions
    login,
    logout,
    restore,
    hasPermission,
    hasAnyPermission,
    hasRole,
    isFrontendRole,
  }
})
