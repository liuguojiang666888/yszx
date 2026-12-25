import axios from 'axios'
import type { AxiosError, AxiosRequestConfig, InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { REQUIRE_LOGIN } from '@/constants/app'
import { refresh as refreshAccessToken } from '@/api/auth'
import { useUserStore } from '@/store/user'
import type { ApiResponse, FieldError, FileError } from '@/types/api'

/** 业务失败时 reject 的错误结构 */
export interface BusinessError {
  code: number
  message: string
  fieldErrors?: FieldError[] | null
  /** 批量导入行级错误（30005 时返回） */
  fileErrors?: FileError[] | null
}

/** 管理端 token 存储键（与学员端隔离） */
export const ADMIN_ACCESS_TOKEN_KEY = 'admin_access_token'

/** 扩展请求配置：标记是否已因 401 重试过（避免刷新后死循环） */
interface RetriableRequestConfig extends InternalAxiosRequestConfig {
  _retried?: boolean
}

/** axios 实例：baseURL 取环境变量 VITE_API_BASE */
const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE,
})

// —— 请求拦截器：附带管理端 token ——
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(ADMIN_ACCESS_TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// —— 刷新令牌单飞（single-flight）：并发 401 只触发一次刷新，其余等待同一结果 ——
let refreshingPromise: Promise<string | null> | null = null

/**
 * 尝试用 refreshToken 换新 accessToken（A-A02）。
 * @return 新 accessToken；刷新失败返回 null（调用方负责清理与跳转）
 */
function tryRefreshToken(): Promise<string | null> {
  if (!refreshingPromise) {
    refreshingPromise = (async () => {
      const userStore = useUserStore()
      const currentRefresh = localStorage.getItem('admin_refresh_token')
      if (!currentRefresh) return null
      try {
        const pair = await refreshAccessToken(currentRefresh)
        // 旧 refreshToken 服务端已拉黑，仅轮换 accessToken（refreshToken 由服务端新签，
        // 但 A-A02 响应同时返回新 refreshToken，这里一并保存）
        userStore.setTokens(pair.accessToken, pair.refreshToken)
        return pair.accessToken
      } catch {
        userStore.forceClear()
        return null
      } finally {
        refreshingPromise = null
      }
    })()
  }
  return refreshingPromise
}

// —— 响应拦截器 ——
// 1) code === 0：直接返回 res.data.data，调用方拿到的就是业务数据
// 2) 业务失败：ElMessage.error 提示 message，并 reject {code, message, fieldErrors}
// 3) HTTP 401：优先刷新令牌重试一次（A-A02）；刷新失败清 token 并跳转登录页
http.interceptors.response.use(
  (response) => {
    const payload = response.data as ApiResponse<any>
    if (payload && payload.code === 0) {
      return payload.data
    }
    const message = payload?.message || '请求失败'
    ElMessage.error(message)
    const error: BusinessError = {
      code: payload?.code ?? -1,
      message,
      fieldErrors: payload?.fieldErrors ?? null,
      fileErrors: payload?.fileErrors ?? null,
    }
    return Promise.reject(error)
  },
  async (err: AxiosError<ApiResponse<any>>) => {
    const status: number | undefined = err?.response?.status
    const payload = err?.response?.data as ApiResponse<any> | undefined
    const config = err.config as RetriableRequestConfig | undefined

    if (status === 401) {
      // 刷新接口自身的 401：不弹提示不跳转，交由 tryRefreshToken 与原请求的拦截器统一处理
      const isRefreshEndpoint = !!config?.url?.includes('/auth/refresh')
      const isAuthEndpoint = isRefreshEndpoint || !!config?.url?.includes('/auth/login')

      if (isRefreshEndpoint) {
        return Promise.reject({
          code: payload?.code ?? 401,
          message: payload?.message || '登录已过期，请重新登录',
          fieldErrors: payload?.fieldErrors ?? null,
        } satisfies BusinessError)
      }

      if (REQUIRE_LOGIN && !isAuthEndpoint && config && !config._retried) {
        config._retried = true
        const newToken = await tryRefreshToken()
        if (newToken) {
          // 刷新成功：换新令牌重放原请求
          config.headers.Authorization = `Bearer ${newToken}`
          return http.request(config)
        }
        // 刷新失败：已清 token，落到下方统一跳转
      }

      if (REQUIRE_LOGIN) {
        // 清 token 并跳转登录页；登录页自身不跳转，避免循环
        localStorage.removeItem(ADMIN_ACCESS_TOKEN_KEY)
        localStorage.removeItem('admin_refresh_token')
        if (!router.currentRoute.value.path.startsWith('/login')) {
          router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
        }
      }
      const message = payload?.message || '登录已过期，请重新登录'
      ElMessage.error(message)
      const error: BusinessError = {
        code: payload?.code ?? 401,
        message,
        fieldErrors: payload?.fieldErrors ?? null,
      }
      return Promise.reject(error)
    }

    const message = payload?.message || err?.message || '网络错误'
    ElMessage.error(message)
    const error: BusinessError = {
      code: payload?.code ?? -1,
      message,
      fieldErrors: payload?.fieldErrors ?? null,
      fileErrors: payload?.fileErrors ?? null,
    }
    return Promise.reject(error)
  },
)

export default http

/**
 * 类型化 GET（响应拦截器已将 code===0 的 data 解包，故泛型即业务数据类型）
 */
export function httpGet<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  // 响应拦截器已解包 data，此处强制按业务数据类型返回
  return http.get(url, config) as unknown as Promise<T>
}

/**
 * 类型化 POST
 */
export function httpPost<T>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  // 响应拦截器已解包 data，此处强制按业务数据类型返回
  return http.post(url, data, config) as unknown as Promise<T>
}

/**
 * 类型化 PUT
 */
export function httpPut<T>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return http.put(url, data, config) as unknown as Promise<T>
}

/**
 * 类型化 DELETE（可带请求体，如批量删除 {ids}）
 */
export function httpDelete<T>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return http.delete(url, { ...config, data } as any) as unknown as Promise<T>
}
