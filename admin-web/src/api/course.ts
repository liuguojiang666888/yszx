/**
 * B站课程库模块接口（A-C01 ~ A-C08）
 * baseURL 已带 /api/admin/v1 前缀；响应拦截器已解包 data，函数直接返回业务数据。
 * 写操作返回 data 为 null（void）。
 */
import { httpDelete, httpGet, httpPost, httpPut } from './http'
import { ADMIN_ACCESS_TOKEN_KEY } from './http'
import type { PageResult } from '@/types/api'

/** 学科字典项（A-C01 附带，页面只依赖自身 course:view） */
export interface SubjectDictItem {
  id: number
  name: string
}

/** A-C01 统计卡 + 学科字典 */
export interface CourseStats {
  totalCourseCount: number
  /** 总时长（小时） */
  totalDurationHours: number
  /** 关联学科数（其他学科不计入） */
  relatedSubjectCount: number
  subjects: SubjectDictItem[]
}

/** A-C02 列表行（主学科为空时 subjectId 缺省，前端 ?? null 兜底） */
export interface CourseItem {
  id: number
  name: string
  subjectId?: number | null
  subjectName?: string | null
  extraSubjects: SubjectDictItem[]
  /** 1 B站 / 2 其他 */
  source: 1 | 2
  durationMinutes: number
  bvid?: string | null
  coverUrl?: string | null
  link?: string | null
  sortOrder?: number | null
  createdAt: string
}

/** A-C03/A-C04 表单入参（subjectIds：新增=额外关联；编辑缺省=不修改、[]=清空） */
export interface CourseFormPayload {
  name: string
  subjectId?: number | null
  subjectIds?: number[] | null
  source: 1 | 2
  durationMinutes: number
  bvid?: string | null
  coverUrl?: string | null
  link?: string | null
}

/** A-C01 统计卡查询 */
export function fetchCourseStats() {
  return httpGet<CourseStats>('/courses/stats')
}

/** A-C02 列表（keyword 模糊匹配名称/BV号；subjectId=0 其他学科） */
export function fetchCourseList(params: {
  keyword?: string
  subjectId?: number
  source?: 1 | 2
  page?: number
  pageSize?: number
}) {
  return httpGet<PageResult<CourseItem>>('/courses', { params })
}

/** A-C03 新增课程 */
export function createCourse(data: CourseFormPayload) {
  return httpPost<void>('/courses', data)
}

/** A-C04 编辑课程（PUT 全量覆盖） */
export function updateCourse(id: number, data: CourseFormPayload) {
  return httpPut<void>(`/courses/${id}`, data)
}

/** A-C05 删除课程（被路线引用 → 30007） */
export function deleteCourse(id: number) {
  return httpDelete<void>(`/courses/${id}`)
}

/** A-C06 导入预览行 */
export interface ImportPreviewRow {
  /** Excel 物理行号 */
  row: number
  /** create 新增 / update 覆盖更新 / warning 警告（优先展示） */
  status: 'create' | 'update' | 'warning'
  name: string
  bvid?: string | null
  durationMinutes: number
  warnings: string[]
}

/** A-C06 批量导入预览响应 */
export interface ImportPreviewResult {
  totalCount: number
  createCount: number
  updateCount: number
  warningCount: number
  rows: ImportPreviewRow[]
  rowsTruncated: boolean
  /** 被学习路线引用的课程数（0=不提示） */
  routeReferencedCourseCount: number
  routeReferencedRouteCount: number
  previewToken: string
}

/** A-C07 导入确认结果 */
export interface ImportConfirmResult {
  createCount: number
  updateCount: number
  totalCount: number
}

/** A-C06 批量导入①：上传 Excel 预览（400+30005 时错误带 fileErrors） */
export function previewCourseImport(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return httpPost<ImportPreviewResult>('/courses/import/preview', formData)
}

/** A-C07 批量导入②：携带预览 token 确认入库 */
export function confirmCourseImport(previewToken: string) {
  return httpPost<ImportConfirmResult>('/courses/import/confirm', { previewToken })
}

/**
 * A-C08 下载导入模板。
 * 用原生 fetch 携带 Authorization 下载 blob——http 实例的响应拦截器会把 blob 当
 * ApiResponse 解包而破坏内容，故不走 httpGet（口径同 A-G03 导出）。
 */
export async function downloadCourseTemplate(): Promise<void> {
  const base = (import.meta.env.VITE_API_BASE as string) || '/api/admin/v1'
  const token = localStorage.getItem(ADMIN_ACCESS_TOKEN_KEY)
  const response = await fetch(`${base}/courses/import/template`, {
    headers: token ? { Authorization: `Bearer ${token}` } : undefined,
  })
  if (!response.ok) {
    throw new Error(response.status === 401 ? '登录已过期，请重新登录' : '模板下载失败，请稍后重试')
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = 'course_import_template.xlsx'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
