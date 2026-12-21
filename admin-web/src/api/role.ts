/**
 * 角色管理模块接口（A-L01 ~ A-L05）
 * 本组接口仅超级管理员可用（后端校验 roleCode，非超管 403/10002），不设前端权限码。
 */
import { httpDelete, httpGet, httpPost, httpPut } from './http'

/** A-L01 角色卡片数据 */
export interface RoleCard {
  id: number
  name: string
  code: string
  description: string | null
  userCount: number
  /** 超管角色：前端显示「全部权限」且不可编辑/删除 */
  isSuperAdmin: boolean
  /** 持有的叶子权限码集合 */
  permissions: string[]
}

/** A-L01 角色列表 */
export function fetchRoleList() {
  return httpGet<RoleCard[]>('/roles')
}

/** A-L02 新增角色入参（code 唯一，重复 → 30001） */
export interface CreateRolePayload {
  name: string
  code: string
  description?: string
}

/** A-L02 新增角色 */
export function createRole(payload: CreateRolePayload) {
  return httpPost<void>('/roles', payload)
}

/** A-L03 删除角色（下有用户 → 30003；超管角色 → 30004） */
export function deleteRole(id: number) {
  return httpDelete<void>(`/roles/${id}`)
}

/** A-L04 权限树叶子节点（checked 仅在叶子上） */
export interface PermissionLeaf {
  id: number
  name: string
  code: string
  checked: boolean
}

/** A-L04 权限树分组（9 个组节点，组上不带 checked） */
export interface PermissionGroup {
  id: number
  name: string
  code: string
  permissions: PermissionLeaf[]
}

/** A-L04 权限树查询（roleId 不传时全部 checked=false） */
export function fetchPermissionTree(roleId?: number) {
  return httpGet<PermissionGroup[]>('/roles/permissions/tree', {
    params: roleId !== undefined ? { roleId } : undefined,
  })
}

/** A-L05 保存角色权限（只传叶子权限 id，全量覆盖；超管角色 → 30004，失败 → 30008） */
export function updateRolePermissions(id: number, permissionIds: number[]) {
  return httpPut<void>(`/roles/${id}/permissions`, { permissionIds })
}
