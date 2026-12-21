import { httpPost } from './http'

/** A-F01 上传结果：直链可直接作为 img src（开发环境 Vite 代理 /files -> MinIO） */
export interface UploadResult {
  url: string
}

/**
 * A-F01 图片上传（登录即可，multipart/form-data，字段名 file）。
 * 类型/大小由服务端校验（10008），失败提示由 http 拦截器统一弹出。
 */
export function uploadImage(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  // 不手写 Content-Type：由 axios 按 FormData 自动生成带 boundary 的头
  return httpPost<UploadResult>('/files/image', formData)
}
