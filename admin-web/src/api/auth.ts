import { httpGet, httpPost } from './http'
import type { AdminInfo } from '@/store/user'

/** A-A01 登录入参（account = 用户名或手机号，Q4） */
export interface LoginPayload {
  account: string
  password: string
}

/** A-A01/A-A02 双令牌响应（04 §2.2） */
export interface TokenPair {
  accessToken: string
  refreshToken: string
}

/** A-A01 后台登录 */
export function login(payload: LoginPayload) {
  return httpPost<TokenPair>('/auth/login', payload)
}

/** A-A02 刷新令牌：携带 X-Refresh-Token（滚动续期，旧 refreshToken 立即失效） */
export function refresh(refreshToken: string) {
  return httpPost<TokenPair>('/auth/refresh', null, {
    headers: { 'X-Refresh-Token': refreshToken },
  })
}

/** A-A03 登出：携带 X-Refresh-Token，幂等 */
export function logout(refreshToken: string | null) {
  return httpPost<void>(
    '/auth/logout',
    null,
    refreshToken ? { headers: { 'X-Refresh-Token': refreshToken } } : undefined,
  )
}

/** A-A04 当前管理员信息（回填菜单/按钮权限上下文，X9） */
export function fetchProfile() {
  return httpGet<AdminInfo>('/auth/profile')
}
