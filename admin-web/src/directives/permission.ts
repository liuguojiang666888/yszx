import type { Directive } from 'vue'
import { useUserStore } from '@/store/user'

/**
 * v-permission="code" 指令骨架：
 * 当前用户 permissionCodes 不含 code 时移除元素（禁用/隐藏按钮等场景）。
 *
 * super_admin 直通：超级管理员由服务端下发全部权限码；
 * 前端亦可按 adminInfo.role === 'super_admin' 直接放行（见 04 附录 A 权限点设计）。
 */
const vPermission: Directive<HTMLElement, string> = (el, binding) => {
  const code = binding.value
  if (!code) return

  const userStore = useUserStore()
  const isSuperAdmin = userStore.adminInfo?.roleCode === 'super_admin'
  const allowed = isSuperAdmin || userStore.permissionCodes.includes(code)

  if (!allowed && el.parentNode) {
    // 骨架阶段采用「移除」策略；后续可按需改为禁用
    el.parentNode.removeChild(el)
  }
}

export default vPermission
