import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'

/** 管理员信息（A-A04 GET /auth/profile 返回结构） */
export interface AdminInfo {
  id: number
  account: string
  roleId: number
  roleName: string
  /** 角色编码；super_admin 为超级管理员（直通权限，见 directives/permission.ts） */
  roleCode: string
  /** 叶子权限码集合 */
  permissions: string[]
}

const TOKEN_KEY = 'admin_access_token'
const REFRESH_TOKEN_KEY = 'admin_refresh_token'

export const useUserStore = defineStore('user', () => {
  /** 访问令牌：localStorage 持久化（TTL 2h） */
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) ?? '')
  /** 刷新令牌：localStorage 持久化（TTL 14d，A-A02 滚动续期） */
  const refreshToken = ref<string>(localStorage.getItem(REFRESH_TOKEN_KEY) ?? '')
  /** 管理员信息（登录/刷新后由 A-A04 装载） */
  const adminInfo = ref<AdminInfo | null>(null)
  /** 操作权限码（A-A04 permissions 回填） */
  const permissionCodes = computed<string[]>(() => adminInfo.value?.permissions ?? [])
  /** 是否已装载 profile（避免重复请求） */
  const profileLoaded = computed(() => adminInfo.value !== null)

  function setTokens(access: string, refresh: string) {
    token.value = access
    refreshToken.value = refresh
    localStorage.setItem(TOKEN_KEY, access)
    localStorage.setItem(REFRESH_TOKEN_KEY, refresh)
  }

  /** 仅保存访问令牌（A-A02 刷新轮换时使用） */
  function setAccessToken(access: string) {
    token.value = access
    localStorage.setItem(TOKEN_KEY, access)
  }

  function clearTokens() {
    token.value = ''
    refreshToken.value = ''
    adminInfo.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
  }

  /** A-A01 登录：签发双令牌后立即装载 profile（X9 权限上下文） */
  async function login(payload: authApi.LoginPayload) {
    const pair = await authApi.login(payload)
    setTokens(pair.accessToken, pair.refreshToken)
    await loadProfile()
  }

  /** A-A03 登出：服务端拉黑令牌后清本地；接口失败也清本地（保证可退出） */
  async function logout() {
    try {
      await authApi.logout(refreshToken.value || null)
    } finally {
      clearTokens()
    }
  }

  /** A-A04 装载当前管理员信息；失败不吞掉 401（由 http 拦截器处理刷新/跳转） */
  async function loadProfile() {
    const info = await authApi.fetchProfile()
    adminInfo.value = info
  }

  /** 登出/刷新失败后的本地清理（不调用服务端） */
  function forceClear() {
    clearTokens()
  }

  return {
    token,
    refreshToken,
    adminInfo,
    permissionCodes,
    profileLoaded,
    setTokens,
    setAccessToken,
    clearTokens,
    login,
    logout,
    loadProfile,
    forceClear,
  }
})
