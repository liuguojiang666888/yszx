import { ADMIN_ACCESS_TOKEN_KEY, httpDelete, httpGet } from './http'
import type { PageResult } from '@/types/api'

/** 操作类型筛选标签（需求 4.5.3 的 7 组，取值与原型 logs.html 下拉 value 一致） */
export const OPERATION_TYPE_OPTIONS = [
  { value: '全部', label: '全部操作' },
  { value: '登录', label: '登录' },
  { value: '新增|创建|上传', label: '新增/创建/上传' },
  { value: '修改|更新|编辑', label: '修改/编辑' },
  { value: '删除', label: '删除' },
  { value: '禁用|启用', label: '禁用/启用' },
  { value: '其他', label: '其他' },
] as const

/** A-G01 列表查询入参（日期为 yyyy-MM-dd，后端按北京时间日界处理） */
export interface LogQueryParams {
  keyword?: string
  operationType?: string
  startDate?: string
  endDate?: string
  page: number
  pageSize: number
}

/** 操作日志行（A-G01/A-G02 同结构） */
export interface OperationLogRow {
  id: number
  username: string
  action: string
  targetType: string
  targetName: string
  ip: string
  createdAt: string
}

/** A-G01 分页查询操作日志；operationType 为「全部」/空时不过滤 */
export function fetchLogs(params: LogQueryParams) {
  const { operationType, ...rest } = params
  const query: Record<string, string | number> = { ...rest }
  if (operationType && operationType !== '全部') {
    query.operationType = operationType
  }
  return httpGet<PageResult<OperationLogRow>>('/logs', { params: query })
}

/** A-G02 日志详情（详情弹窗 7 字段） */
export function fetchLogDetail(id: number) {
  return httpGet<OperationLogRow>(`/logs/${id}`)
}

/** A-G04 清空日志（后端物理删除后自留一条清空记录） */
export function clearLogs() {
  return httpDelete<void>('/logs')
}

/**
 * 从 Content-Disposition 解析下载文件名：
 * 优先 RFC 5987 的 filename*=UTF-8''...（百分号解码），退回 filename=（剥引号），
 * 均失败时用默认名（Y7：Spring 会同时输出 RFC 2047 编码字，不能按第一个 filename= 解析）。
 */
function parseFileName(contentDisposition: string | null): string {
  if (!contentDisposition) return '操作日志.csv'
  const star = /filename\*=UTF-8''([^;]+)/i.exec(contentDisposition)
  if (star?.[1]) {
    try {
      return decodeURIComponent(star[1].trim())
    } catch {
      /* 编码异常时继续走 filename= 兜底 */
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(contentDisposition)
  if (plain?.[1]) return plain[1].trim()
  return '操作日志.csv'
}

/**
 * A-G03 导出 CSV（带 UTF-8 BOM）。
 * 用原生 fetch 携带 Authorization 下载 blob——http 实例的响应拦截器会把 blob 当
 * ApiResponse 解包而破坏内容，故不走 httpGet。
 */
export async function exportLogs(): Promise<void> {
  const base = (import.meta.env.VITE_API_BASE as string) || '/api/admin/v1'
  const token = localStorage.getItem(ADMIN_ACCESS_TOKEN_KEY)
  const response = await fetch(`${base}/logs/export`, {
    headers: token ? { Authorization: `Bearer ${token}` } : undefined,
  })
  if (!response.ok) {
    throw new Error(response.status === 401 ? '登录已过期，请重新登录' : '导出失败，请稍后重试')
  }
  const blob = await response.blob()
  const fileName = parseFileName(response.headers.get('Content-Disposition'))
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
