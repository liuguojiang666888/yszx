import { defineStore } from 'pinia'
import { ref } from 'vue'

/** 菜单节点（骨架占位） */
export interface MenuNode {
  path: string
  title: string
  /** 权限码；按权限码渲染，见 04 附录 A */
  permission: string
}

export const usePermissionStore = defineStore('permission', () => {
  // TODO: 菜单与操作权限码由 GET /auth/profile 装载（X9 服务端装载口径），
  // 本骨架阶段为占位，不自行拼装菜单。
  /** 动态菜单（待服务端下发） */
  const menus = ref<MenuNode[]>([])
  /** 操作权限码（待服务端下发） */
  const permissionCodes = ref<string[]>([])

  /** 是否拥有某个操作权限码 */
  function hasPermission(code: string): boolean {
    return permissionCodes.value.includes(code)
  }

  return { menus, permissionCodes, hasPermission }
})
