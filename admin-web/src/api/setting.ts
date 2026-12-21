import axios from 'axios'
import { httpGet, httpPut, httpPost } from './http'

/** 系统设置四项（A-T01 ~ A-T03 同结构；siteName 后端已兜底「云枢智学」） */
export interface SystemSettings {
  siteName: string
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}

/** A-T01 读取系统设置（登录即可，无权限码） */
export function fetchSettings() {
  return httpGet<SystemSettings>('/settings')
}

/** A-T02 保存系统设置（system:setting；空白项后端存 NULL，返回保存后的最新配置） */
export function updateSettings(payload: SystemSettings) {
  return httpPut<SystemSettings>('/settings', payload)
}

/** A-T03 恢复默认设置（system:setting；返回重置后的最新配置） */
export function resetSettings() {
  return httpPost<SystemSettings>('/settings/reset')
}

/**
 * 公开站点实例（不带 /api/admin/v1 baseURL 与登录态拦截器）：
 * P-S01 学员端公开接口（04 §4.9、D4-23），登录页未登录时读取。
 */
const publicHttp = axios.create()

/** P-S01 读取站点配置（公开；失败由调用方静默降级为默认品牌名） */
export async function fetchPublicSiteSettings(): Promise<SystemSettings> {
  const res = await publicHttp.get<{ code: number; message: string; data: SystemSettings }>(
    '/api/portal/v1/settings',
  )
  if (res.data?.code !== 0) {
    throw new Error(res.data?.message || '读取站点配置失败')
  }
  return res.data.data
}
