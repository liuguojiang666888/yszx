/**
 * 学科管理模块接口（A-S01 ~ A-S11）
 * baseURL 已带 /api/admin/v1 前缀；响应拦截器已解包 data，函数直接返回业务数据。
 * 写操作返回 data 为 null（void）。
 */
import { httpDelete, httpGet, httpPost, httpPut } from './http'

/** A-S01 学科统计卡（宽口径，只排除逻辑删除记录） */
export interface SubjectStats {
  /** 总学科数 */
  totalSubjectCount: number
  /** 有阶段的学科数（至少 1 个未删除阶段） */
  hasStageSubjectCount: number
  /** 阶段总数 */
  stageCount: number
  /** 题目总数 */
  questionCount: number
}

/** A-S02 阶段项（管理端返回全部未删除阶段，含已停用，便于重新启用） */
export interface StageItem {
  id: number
  name: string
  /** Emoji 图标，可为 null（展示时前端兜底 📁） */
  icon: string | null
  sortOrder: number
  /** 1 启用 / 0 停用 */
  status: 1 | 0
  questionCount: number
}

/** A-S02 学科卡片（列表已按 sortOrder 升序返回） */
export interface SubjectCard {
  id: number
  name: string
  icon: string
  description: string
  themeColor: string
  sortOrder: number
  courseCount: number
  routeCount: number
  questionCount: number
  stages: StageItem[]
}

/** A-S03 / A-S04 学科新增/编辑入参（名称唯一，30001） */
export interface SubjectFormPayload {
  name: string
  icon: string
  description: string
  themeColor: string
}

/** A-S05 / A-S09 上移/下移方向（首/末位再移动为空操作） */
export type SortMove = 'up' | 'down'

/** A-S07 / A-S08 阶段新增/编辑入参（同一学科内阶段名唯一，30001） */
export interface StageFormPayload {
  name: string
  icon?: string
}

/** A-S01 统计卡查询 */
export function fetchSubjectStats() {
  return httpGet<SubjectStats>('/subjects/stats')
}

/** A-S02 学科卡片列表（升序，含全部未删除阶段） */
export function fetchSubjectList() {
  return httpGet<SubjectCard[]>('/subjects')
}

/** A-S03 新增学科 */
export function createSubject(payload: SubjectFormPayload) {
  return httpPost<void>('/subjects', payload)
}

/** A-S04 编辑学科 */
export function updateSubject(id: number, payload: SubjectFormPayload) {
  return httpPut<void>(`/subjects/${id}`, payload)
}

/** A-S05 学科上移/下移（逐次移动一格） */
export function moveSubject(id: number, move: SortMove) {
  return httpPut<void>('/subjects/sort', { id, move })
}

/** A-S06 删除学科（有阶段/题目/课程/路线关联时 30007 阻止） */
export function deleteSubject(id: number) {
  return httpDelete<void>(`/subjects/${id}`)
}

/** A-S07 新增阶段 */
export function createStage(subjectId: number, payload: StageFormPayload) {
  return httpPost<void>(`/subjects/${subjectId}/stages`, payload)
}

/** A-S08 编辑阶段 */
export function updateStage(subjectId: number, stageId: number, payload: StageFormPayload) {
  return httpPut<void>(`/subjects/${subjectId}/stages/${stageId}`, payload)
}

/** A-S09 阶段上移/下移（语义同 A-S05） */
export function moveStage(subjectId: number, stageId: number, move: SortMove) {
  return httpPut<void>(`/subjects/${subjectId}/stages/sort`, { id: stageId, move })
}

/** A-S10 阶段启用/停用（停用后题目不可展示） */
export function updateStageStatus(subjectId: number, stageId: number, status: 1 | 0) {
  return httpPut<void>(`/subjects/${subjectId}/stages/${stageId}/status`, { status })
}

/** A-S11 删除阶段（下有题目 → 30007） */
export function deleteStage(subjectId: number, stageId: number) {
  return httpDelete<void>(`/subjects/${subjectId}/stages/${stageId}`)
}
