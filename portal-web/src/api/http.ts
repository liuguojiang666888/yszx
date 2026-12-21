import axios from 'axios'
import type { AxiosError, AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import type { ApiResponse } from '@/types/api'
import { clearToken, getToken } from '@/utils/token'

/** axios 实例：baseURL 取环境变量，拦截器统一处理 token 与响应包 */
const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE,
})

// 请求拦截器：附带 Authorization: Bearer <token>
http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：code === 0 直接返回 data；业务失败提示并 reject {code, message, fieldErrors}
// 注：axios 拦截器类型签名要求返回 AxiosResponse，运行时此处已解包为业务 data，故用 any 对齐类型
http.interceptors.response.use(
  (res: AxiosResponse<ApiResponse<unknown>>): any => {
    const body = res.data
    if (body && body.code === 0) {
      return body.data
    }
    const message = body?.message || '请求失败'
    ElMessage.error(message)
    return Promise.reject({
      code: body?.code,
      message,
      fieldErrors: body?.fieldErrors ?? null,
    })
  },
  (error: AxiosError<{ message?: string }>) => {
    // HTTP 401：清 token 并跳转登录页（登录页自身不跳转，避免循环）
    if (error.response?.status === 401) {
      clearToken()
      const current = router.currentRoute.value
      if (current.path !== '/login') {
        router.replace({ path: '/login', query: { redirect: current.fullPath } })
      }
      const message = '登录已过期，请重新登录'
      ElMessage.error(message)
      return Promise.reject({ code: 401, message, fieldErrors: null })
    }
    const message =
      error.response?.data?.message || error.message || '网络异常，请稍后重试'
    ElMessage.error(message)
    return Promise.reject({ code: -1, message, fieldErrors: null })
  },
)

export default http
