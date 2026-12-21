import { defineStore } from 'pinia'
import { clearToken, getToken, setToken } from '@/utils/token'

/**
 * 用户与登录态 store（docs/design/02.整体架构设计.md §4.3 关键状态）
 * token 持久化到 localStorage（键名 portal_access_token）。
 */
export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken() ?? '',
    profile: null as unknown,
  }),
  actions: {
    setToken(token: string) {
      this.token = token
      setToken(token)
    },
    removeToken() {
      this.token = ''
      clearToken()
    },
    // TODO: 登录 —— 调用 auth 模块登录接口（P-A01），成功后 setToken 并拉取个人信息
    async login() {
      // TODO: 待接口接入
    },
  },
})
