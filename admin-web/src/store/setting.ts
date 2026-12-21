import { defineStore } from 'pinia'
import { fetchSettings, type SystemSettings } from '@/api/setting'

/** 品牌名兜底（与后端 A-T01 的 siteName 兜底口径一致） */
const DEFAULT_SITE_NAME = '云枢智学'

/**
 * 系统设置全局状态：侧边栏/顶栏品牌区与浏览器标题读取这里，
 * 保证系统设置页保存后各处展示即时更新，无需刷新页面。
 */
export const useSettingStore = defineStore('setting', {
  state: () => ({
    settings: null as SystemSettings | null,
    /** 是否已成功加载过（load 幂等，避免布局与页面重复请求） */
    loaded: false,
  }),
  getters: {
    siteName: (state) => state.settings?.siteName || DEFAULT_SITE_NAME,
  },
  actions: {
    /** 拉取 A-T01 并同步浏览器标题；已加载则跳过，需强制刷新时传 force */
    async load(force = false) {
      if (this.loaded && !force) return
      try {
        this.apply(await fetchSettings())
      } catch {
        // 未登录/网络失败：http 拦截器已提示，品牌区回退默认名
        this.settings ??= null
      }
    },
    /** 以最新配置覆盖本地状态（A-T02/A-T03 返回值、A-T01 均走此入口）并同步标题 */
    apply(settings: SystemSettings) {
      this.settings = settings
      this.loaded = true
      document.title = `${settings.siteName || DEFAULT_SITE_NAME} · 管理后台`
    },
  },
})
