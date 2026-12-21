/**
 * 后台用户管理模块接口（A-M01 ~ A-M09）
 * baseURL 已带 /api/admin/v1 前缀；响应拦截器已解包 data，函数直接返回业务数据。
 */
import { httpDelete, httpGet, httpPost, httpPut } from './http'
import type { PageResult } from '@/types/api'

/** A-M01 用户分页查询条件（空值字段不传，由页面组装） */
export interface UserPageQuery {
  /** 模糊匹配用户名/手机号 */
  keyword?: string
  /** 角色筛选 */
  roleId?: number
  /** 1 启用 / 0 禁用 */
  status?: 0 | 1
  /** 从 1 起，默认 1 */
  page?: number
  /** 默认 10，最大 100 */
  pageSize?: number
}

/** A-M01 用户列表行 */
export interface AdminUserRow {
  id: number
  username: string
  mobile: string
  email: string | null
  roleId: number
  roleName: string
  status: 0 | 1
  /** 1 内置账号：角色只读、不可删除 */
  isBuiltin: 0 | 1
  lastLoginAt: string | null
  createdAt: string
}

/** A-M01 用户分页查询 */
export function fetchUserPage(params: UserPageQuery) {
  return httpGet<PageResult<AdminUserRow>>('/users', { params })
}

/** A-M02 新增用户入参（mobile 正则 ^1[3-9]\d{9}$，password 6~20 位） */
export interface CreateUserPayload {
  username: string
  mobile: string
  email?: string
  roleId: number
  password: string
  status: 0 | 1
}

/** A-M02 新增用户（30001 用户名已存在 / 30002 手机号已存在 / 30004 超管角色） */
export function createUser(payload: CreateUserPayload) {
  return httpPost<void>('/users', payload)
}

/** A-M03 编辑用户入参（newPassword 空 = 不修改密码） */
export interface UpdateUserPayload {
  username: string
  mobile: string
  email?: string
  roleId: number
  newPassword?: string
  status: 0 | 1
}

/** A-M03 编辑用户（内置账号角色只读；不能把自己置为禁用 → 30004） */
export function updateUser(id: number, payload: UpdateUserPayload) {
  return httpPut<void>(`/users/${id}`, payload)
}

/** A-M04 批量启用/禁用（单条操作复用；目标含自己且 status=0 → 30004） */
export function batchUpdateUserStatus(ids: number[], status: 0 | 1) {
  return httpPut<void>('/users/batch-status', { ids, status })
}

/** A-M05 删除单个用户（内置账号/不能删自己 → 30004） */
export function deleteUser(id: number) {
  return httpDelete<void>(`/users/${id}`)
}

/** A-M06 批量删除用户（规则同 A-M05） */
export function batchDeleteUsers(ids: number[]) {
  return httpDelete<void>('/users/batch', { ids })
}

/** A-M07 重置密码：返回一次性明文默认密码 */
export function resetUserPassword(id: number) {
  return httpPost<{ defaultPassword: string }>(`/users/${id}/reset-password`)
}

/** A-M08 最近操作记录（该管理员最近 10 条，倒序） */
export interface RecentOperation {
  id: number
  action: string
  targetType: string
  targetName: string
  createdAt: string
}

/** A-M08 用户详情 */
export interface AdminUserDetail extends AdminUserRow {
  avatarUrl: string | null
  recentOperations: RecentOperation[]
}

/** A-M08 用户详情查询 */
export function fetchUserDetail(id: number) {
  return httpGet<AdminUserDetail>(`/users/${id}/detail`)
}

/** A-M09 角色下拉选项（已排除超管角色） */
export interface RoleOption {
  id: number
  name: string
  code: string
}

/** A-M09 角色下拉选项（供筛选与表单） */
export function fetchUserRoleOptions() {
  return httpGet<RoleOption[]>('/users/role-options')
}
