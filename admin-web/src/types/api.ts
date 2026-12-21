/** 字段级错误（后端 fieldErrors 项） */
export interface FieldError {
  field: string
  reason: string
}

/** 统一响应结构（04 §2 / D4-1）：成功 code === 0 */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  fieldErrors?: FieldError[] | null
}

/** 分页结果 */
export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  pageSize: number
}
