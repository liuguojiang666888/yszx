/**
 * 数据看板模块接口（A-D01 ~ A-D04）
 * 统一走 httpGet：响应拦截器已解包 data，失败时统一弹错并 reject
 */
import { httpGet } from './http'
import type { OperationLogRow } from './log'
import type { PageResult } from '@/types/api'

/** 统计卡片项（A-D01，固定 4 项：学科 / 题目 / 用户 / 面试） */
export interface StatItem {
  key: 'subject' | 'question' | 'student' | 'interview'
  label: string
  value: number
  trendText: string
  trendDirection: 'up' | 'down' | 'flat'
}

/** A-D01 概览返回 */
export interface DashboardOverview {
  stats: StatItem[]
}

/** 用户增长单点：date 为北京日期（yyyy-MM-dd），count 为截至当日累计注册总数 */
export interface UserGrowthPoint {
  date: string
  count: number
}

/** 题目学科分布项（A-D03，后端含 count=0，前端展示时过滤） */
export interface QuestionDistributionItem {
  subjectId: number
  subjectName: string
  count: number
}

/** A-D02 时间范围：仅允许 7/30/90（其余值后端返回 10000） */
export type GrowthRange = 7 | 30 | 90

/** A-D01 统计概览 */
export function fetchDashboardOverview() {
  return httpGet<DashboardOverview>('/dashboard/overview')
}

/** A-D02 用户增长趋势（默认 7 天） */
export function fetchUserGrowth(range: GrowthRange = 7) {
  return httpGet<UserGrowthPoint[]>('/dashboard/user-growth', { params: { range } })
}

/** A-D03 题目学科分布（含 count=0 项） */
export function fetchQuestionDistribution() {
  return httpGet<QuestionDistributionItem[]>('/dashboard/question-distribution')
}

/** A-D04 最近活动（看板固定 pageSize=5） */
export function fetchRecentActivities(page = 1, pageSize = 5) {
  return httpGet<PageResult<OperationLogRow>>('/dashboard/recent-activities', {
    params: { page, pageSize },
  })
}
