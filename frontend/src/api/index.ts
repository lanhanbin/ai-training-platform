import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import type { ApiResponse, TokenResponse } from '@/types/auth'

// ============================================================
// Token 存储 Key
// ============================================================
export const STORAGE_KEYS = {
  ACCESS_TOKEN: 'access_token',
  REFRESH_TOKEN: 'refresh_token',
  USER_INFO: 'user_info',
} as const

// ============================================================
// Axios 实例
// ============================================================
const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' },
})

// ============================================================
// Token 刷新锁 — 防止并发 401 时多次刷新
// ============================================================
let isRefreshing = false
let refreshSubscribers: Array<(token: string) => void> = []

function onRefreshed(token: string) {
  refreshSubscribers.forEach((cb) => cb(token))
  refreshSubscribers = []
}

function addRefreshSubscriber(cb: (token: string) => void) {
  refreshSubscribers.push(cb)
}

// ============================================================
// Token 工具函数
// ============================================================
function getAccessToken(): string | null {
  return localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN)
}

function getRefreshToken(): string | null {
  return localStorage.getItem(STORAGE_KEYS.REFRESH_TOKEN)
}

function setTokens(accessToken: string, refreshToken: string) {
  localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, accessToken)
  localStorage.setItem(STORAGE_KEYS.REFRESH_TOKEN, refreshToken)
}

function clearTokens() {
  localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN)
  localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN)
  localStorage.removeItem(STORAGE_KEYS.USER_INFO)
}

// ============================================================
// 刷新 Token API（绕过 axios 实例，直接调用 raw axios）
// ============================================================
async function refreshAccessToken(): Promise<string> {
  const refreshToken = getRefreshToken()
  if (!refreshToken) {
    throw new Error('No refresh token')
  }

  const baseURL = import.meta.env.VITE_API_BASE_URL || '/api'
  const response = await axios.post<ApiResponse<TokenResponse>>(
    `${baseURL}/api/auth/refresh`,
    { refreshToken },
  )

  if (response.data?.code === 200 && response.data?.data) {
    const { accessToken, refreshToken: newRefreshToken } = response.data.data
    setTokens(accessToken, newRefreshToken)
    return accessToken
  }

  throw new Error('Refresh failed')
}

// ============================================================
// 请求拦截器 — 自动附加 AccessToken
// ============================================================
apiClient.interceptors.request.use(
  (config) => {
    const token = getAccessToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

// ============================================================
// 私有路径白名单 — 这些路径返回 401 时不触发刷新
// (因为 refresh 请求本身认证走 refresh token，不走 access token)
// ============================================================
const REFRESH_WHITELIST = ['/api/auth/refresh']

// ============================================================
// 响应拦截器 — Token 自动刷新 + 统一错误处理
// ============================================================
apiClient.interceptors.response.use(
  (response) => response.data,
  async (error: AxiosError<ApiResponse>) => {
    const originalRequest = error.config as InternalAxiosRequestConfig & { _retry?: boolean }

    // 401 处理：尝试刷新 Token
    if (error.response?.status === 401 && originalRequest && !originalRequest._retry) {
      const url = originalRequest.url || ''

      // 刷新接口本身不重试
      if (REFRESH_WHITELIST.some((path) => url.includes(path))) {
        clearTokens()
        router.push('/login')
        return Promise.reject(error)
      }

      // 如果正在刷新，排队等待
      if (isRefreshing) {
        return new Promise((resolve) => {
          addRefreshSubscriber((newToken: string) => {
            originalRequest.headers.Authorization = `Bearer ${newToken}`
            resolve(apiClient(originalRequest))
          })
        })
      }

      // 开始刷新
      isRefreshing = true
      originalRequest._retry = true

      try {
        const newToken = await refreshAccessToken()
        isRefreshing = false
        onRefreshed(newToken)

        // 重试原请求
        originalRequest.headers.Authorization = `Bearer ${newToken}`
        return apiClient(originalRequest)
      } catch (refreshError) {
        isRefreshing = false
        refreshSubscribers = []
        clearTokens()
        router.push('/login')
        ElMessage.error('登录已过期，请重新登录')
        return Promise.reject(refreshError)
      }
    }

    // 其他状态码错误处理
    if (error.response) {
      const { status, data } = error.response
      switch (status) {
        case 403:
          ElMessage.error(data?.message || '没有操作权限')
          break
        case 404:
          ElMessage.error(data?.message || '请求的资源不存在')
          break
        case 500:
          ElMessage.error(data?.message || '服务器内部错误')
          break
        default:
          ElMessage.error(data?.message || '请求失败')
      }
    } else {
      ElMessage.error('网络连接异常')
    }
    return Promise.reject(error)
  },
)

export default apiClient
