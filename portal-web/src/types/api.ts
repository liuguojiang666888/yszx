/** 字段级校验错误（登录/注册等表单场景，对应 fieldErrors） */
export interface FieldError {
  field: string
  reason: string
}

/** 统一响应体（docs/design/04.API接口设计.md §2） */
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
