<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { Component } from 'vue'
import { ChatLineSquare, Collection, Document, UserFilled } from '@element-plus/icons-vue'
import {
  fetchDashboardOverview,
  fetchQuestionDistribution,
  fetchRecentActivities,
  fetchUserGrowth,
  type GrowthRange,
  type QuestionDistributionItem,
  type StatItem,
  type UserGrowthPoint,
} from '@/api/dashboard'
import type { OperationLogRow } from '@/api/log'
import { useECharts, type EChartsInstance } from '@/utils/echarts'

const router = useRouter()

/** 千分位格式化：统计值、坐标轴、图例数量统一口径 */
function formatNumber(value: number): string {
  return value.toLocaleString('en-US')
}

// —— A-D01 统计卡片 ——
// 初始即为加载中，避免首帧闪现空态
const overviewLoading = ref(true)
const overviewError = ref(false)
const stats = ref<StatItem[]>([])

/** 卡片图标：学科 / 题目 / 注册用户 / AI面试 */
const STAT_ICON: Record<StatItem['key'], Component> = {
  subject: Collection,
  question: Document,
  student: UserFilled,
  interview: ChatLineSquare,
}

/** 图标底色分组，与原型 purple / green / blue / orange 一一对应 */
const STAT_COLOR_CLASS: Record<StatItem['key'], string> = {
  subject: 'purple',
  question: 'green',
  student: 'blue',
  interview: 'orange',
}

async function loadOverview() {
  overviewLoading.value = true
  overviewError.value = false
  try {
    stats.value = (await fetchDashboardOverview()).stats
  } catch {
    // 业务错误提示由 http 拦截器统一弹出，此处只落失败态
    stats.value = []
    overviewError.value = true
  } finally {
    overviewLoading.value = false
  }
}

/** 趋势箭头：up=↑、down=↓、flat=— */
function trendArrow(direction: StatItem['trendDirection']): string {
  if (direction === 'up') return '↑'
  if (direction === 'down') return '↓'
  return '—'
}

// —— A-D02 用户增长趋势 ——
const RANGE_OPTIONS: { label: string; value: GrowthRange }[] = [
  { label: '7天', value: 7 },
  { label: '30天', value: 30 },
  { label: '90天', value: 90 },
]

const growthRange = ref<GrowthRange>(7)
const growthLoading = ref(true)
const growthError = ref(false)
const growthData = ref<UserGrowthPoint[]>([])

const growthEl = ref<HTMLDivElement | null>(null)
let growthChart: EChartsInstance | null = null
let disposeGrowthChart: (() => void) | null = null
/** 切换范围的请求序号：只采纳最后一次请求的结果 */
let growthRequestId = 0

async function loadGrowth() {
  const requestId = ++growthRequestId
  growthLoading.value = true
  growthError.value = false
  try {
    const points = await fetchUserGrowth(growthRange.value)
    if (requestId !== growthRequestId) return // 过期响应直接丢弃
    growthData.value = points
    renderGrowthChart()
  } catch {
    if (requestId !== growthRequestId) return
    growthData.value = []
    growthError.value = true
    growthChart?.clear()
  } finally {
    if (requestId === growthRequestId) growthLoading.value = false
  }
}

function switchGrowthRange(range: GrowthRange) {
  if (range === growthRange.value || growthLoading.value) return
  growthRange.value = range
  loadGrowth()
}

function renderGrowthChart() {
  if (!growthChart) return
  if (!growthData.value.length) {
    growthChart.clear()
    return
  }
  growthChart.setOption(
    {
      grid: { left: 8, right: 56, top: 24, bottom: 8, containLabel: true },
      tooltip: {
        trigger: 'axis',
        valueFormatter: (value: unknown) =>
          typeof value === 'number' ? formatNumber(value) : String(value),
      },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        // 保留完整日期供 tooltip 展示，轴标签截为 MM-DD
        data: growthData.value.map((point) => point.date),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#dcdfe6' } },
        axisLabel: {
          color: '#909399',
          formatter: (value: string) => value.slice(5),
          // 30/90 天自动隔点显示并隐藏重叠标签
          hideOverlap: true,
        },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: '#ebeef5' } },
        axisLabel: { color: '#909399', formatter: (value: number) => formatNumber(value) },
      },
      series: [
        {
          name: '累计注册用户',
          type: 'line',
          smooth: true,
          showSymbol: false,
          symbol: 'circle',
          symbolSize: 6,
          lineStyle: { width: 2, color: '#257de0' },
          itemStyle: { color: '#257de0' },
          areaStyle: { color: 'rgba(37, 125, 224, 0.14)' },
          // 仅末端直接标注最新值，避免逐点数字拥挤
          endLabel: {
            show: true,
            formatter: (params: { value: unknown }) =>
              typeof params.value === 'number' ? formatNumber(params.value) : String(params.value),
            color: '#303133',
            fontWeight: 600,
            fontSize: 12,
          },
          data: growthData.value.map((point) => point.count),
        },
      ],
    },
    true,
  )
}

// —— A-D03 题目学科分布 ——
const distLoading = ref(true)
const distError = ref(false)
const distAll = ref<QuestionDistributionItem[]>([])

/** 展示项：过滤 count=0 的学科（全为 0 即空态） */
const distList = computed(() => distAll.value.filter((item) => item.count > 0))

/** 饼图分类色板（固定顺序），按学科在全量结果中的序号取色，过滤后颜色不漂移 */
const PIE_COLORS = [
  '#257de0',
  '#f47230',
  '#00b894',
  '#f2a600',
  '#ee7fac',
  '#008a17',
  '#6a4ce2',
  '#ec4647',
]
let subjectColorMap = new Map<number, string>()

function colorOf(subjectId: number): string {
  return subjectColorMap.get(subjectId) ?? PIE_COLORS[0]
}

const distEl = ref<HTMLDivElement | null>(null)
let distChart: EChartsInstance | null = null
let disposeDistChart: (() => void) | null = null

async function loadDistribution() {
  distLoading.value = true
  distError.value = false
  try {
    const items = await fetchQuestionDistribution()
    distAll.value = items
    subjectColorMap = new Map(
      items.map((item, index) => [item.subjectId, PIE_COLORS[index % PIE_COLORS.length]]),
    )
    renderDistChart()
  } catch {
    distAll.value = []
    subjectColorMap = new Map()
    distError.value = true
    distChart?.clear()
  } finally {
    distLoading.value = false
  }
}

function renderDistChart() {
  if (!distChart) return
  if (!distList.value.length) {
    distChart.clear()
    return
  }
  distChart.setOption(
    {
      tooltip: {
        trigger: 'item',
        formatter: '{b}: {c} ({d}%)',
      },
      series: [
        {
          name: '题目数量',
          type: 'pie',
          radius: ['45%', '70%'],
          center: ['50%', '50%'],
          // 2px 白边在扇区之间留出表面间隙
          itemStyle: { borderColor: '#ffffff', borderWidth: 2 },
          label: { show: false },
          data: distList.value.map((item) => ({
            name: item.subjectName,
            value: item.count,
            itemStyle: { color: colorOf(item.subjectId) },
          })),
        },
      ],
    },
    true,
  )
}

// —— A-D04 最近活动 ——
const activitiesLoading = ref(true)
const activitiesError = ref(false)
const activities = ref<OperationLogRow[]>([])

async function loadActivities() {
  activitiesLoading.value = true
  activitiesError.value = false
  try {
    const result = await fetchRecentActivities(1, 5)
    activities.value = result.list
  } catch {
    activities.value = []
    activitiesError.value = true
  } finally {
    activitiesLoading.value = false
  }
}

/** 详情列：对象类型 · 对象描述（任一为空时只展示非空部分） */
function activityDetail(row: OperationLogRow): string {
  return [row.targetType, row.targetName].filter(Boolean).join(' · ')
}

/** 操作标签配色（与操作日志页一致的语义配色） */
function actionTagType(action: string): 'primary' | 'success' | 'warning' | 'danger' | 'info' {
  if (action.includes('登录')) return 'primary'
  if (/新增|创建|上传/.test(action)) return 'success'
  if (/修改|更新|编辑|禁用|启用/.test(action)) return 'warning'
  if (action.includes('删除')) return 'danger'
  return 'info'
}

function goAllLogs() {
  router.push('/system/log')
}

/** 窗口尺寸变化时重算两张图表 */
function handleResize() {
  growthChart?.resize()
  distChart?.resize()
}

onMounted(() => {
  if (growthEl.value) {
    const instance = useECharts(growthEl.value)
    growthChart = instance.chart
    disposeGrowthChart = instance.dispose
  }
  if (distEl.value) {
    const instance = useECharts(distEl.value)
    distChart = instance.chart
    disposeDistChart = instance.dispose
  }
  window.addEventListener('resize', handleResize)
  loadOverview()
  loadGrowth()
  loadDistribution()
  loadActivities()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  disposeGrowthChart?.()
  disposeDistChart?.()
  growthChart = null
  distChart = null
})
</script>

<template>
  <div class="dashboard-page">
    <h2 class="page-title">数据看板</h2>

    <!-- 统计卡片（A-D01） -->
    <section v-loading="overviewLoading" class="stats-section">
      <div v-if="stats.length" class="stats-grid">
        <div v-for="item in stats" :key="item.key" class="stat-card">
          <div class="stat-icon" :class="STAT_COLOR_CLASS[item.key]">
            <el-icon :size="26"><component :is="STAT_ICON[item.key]" /></el-icon>
          </div>
          <div class="stat-info">
            <h3>{{ formatNumber(item.value) }}</h3>
            <p>{{ item.label }}</p>
            <div class="stat-trend" :class="item.trendDirection">
              <span>{{ trendArrow(item.trendDirection) }}</span>
              <span>{{ item.trendText }}</span>
            </div>
          </div>
        </div>
      </div>
      <div v-else-if="!overviewLoading" class="state-card">
        <el-empty
          :image-size="80"
          :description="overviewError ? '统计数据加载失败，请稍后重试' : '暂无统计数据'"
        />
      </div>
    </section>

    <!-- 图表区 -->
    <div class="chart-row">
      <!-- 用户增长趋势（A-D02） -->
      <section class="chart-card">
        <div class="card-header">
          <h3 class="card-title">用户增长趋势</h3>
          <div class="chart-filter">
            <el-button
              v-for="option in RANGE_OPTIONS"
              :key="option.value"
              size="small"
              :type="growthRange === option.value ? 'primary' : ''"
              @click="switchGrowthRange(option.value)"
            >
              {{ option.label }}
            </el-button>
          </div>
        </div>
        <div v-loading="growthLoading" class="chart-body growth-body">
          <div ref="growthEl" class="growth-chart" />
          <div
            v-if="!growthLoading && (growthError || !growthData.length)"
            class="chart-state"
          >
            <el-empty
              :image-size="72"
              :description="growthError ? '加载失败，请稍后重试' : '暂无增长数据'"
            />
          </div>
        </div>
      </section>

      <!-- 题目学科分布（A-D03）：饼图 + 右侧色块图例列表 -->
      <section class="chart-card">
        <div class="card-header">
          <h3 class="card-title">题目学科分布</h3>
        </div>
        <div v-loading="distLoading" class="chart-body dist-body">
          <div ref="distEl" class="dist-chart" />
          <div v-if="distList.length" class="dist-list">
            <div v-for="item in distList" :key="item.subjectId" class="dist-item">
              <span
                class="dist-swatch"
                :style="{ backgroundColor: colorOf(item.subjectId) }"
              />
              <span class="dist-name" :title="item.subjectName">{{ item.subjectName }}</span>
              <span class="dist-count">{{ formatNumber(item.count) }}</span>
            </div>
          </div>
          <div
            v-if="!distLoading && (distError || !distList.length)"
            class="chart-state"
          >
            <el-empty
              :image-size="72"
              :description="distError ? '加载失败，请稍后重试' : '暂无题目分布数据'"
            />
          </div>
        </div>
      </section>
    </div>

    <!-- 最近活动（A-D04） -->
    <section class="activity-card">
      <div class="card-header">
        <h3 class="card-title">最近活动</h3>
        <el-button size="small" @click="goAllLogs">查看全部</el-button>
      </div>
      <el-table
        v-loading="activitiesLoading"
        element-loading-text="加载中..."
        :data="activities"
        :empty-text="activitiesError ? '加载失败，请稍后重试' : '暂无最近活动'"
      >
        <el-table-column label="用户" min-width="140">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar">{{ row.username.slice(0, 1) }}</span>
              <span class="user-name">{{ row.username }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-tag :type="actionTagType(row.action)" disable-transitions>
              {{ row.action }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="详情" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">{{ activityDetail(row) }}</template>
        </el-table-column>
        <el-table-column label="时间" width="180">
          <template #default="{ row }">{{ row.createdAt }}</template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<style scoped>
.page-title {
  margin: 0 0 20px;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-primary);
}

/* 统计卡片 */
.stats-section {
  min-height: 120px;
  margin-bottom: 24px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
  padding: 24px;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.stat-icon {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border-radius: 14px;
}

.stat-icon.purple {
  background: rgba(114, 69, 209, 0.1);
  color: #7245d1;
}
.stat-icon.green {
  background: rgba(103, 194, 58, 0.1);
  color: #67c23a;
}
.stat-icon.blue {
  background: rgba(64, 158, 255, 0.1);
  color: #409eff;
}
.stat-icon.orange {
  background: rgba(230, 162, 60, 0.1);
  color: #e6a23c;
}

.stat-info {
  min-width: 0;
}

.stat-info h3 {
  margin: 0 0 4px;
  font-size: 28px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--text-primary);
}

.stat-info p {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.stat-trend {
  display: inline-flex;
  gap: 4px;
  margin-top: 4px;
  font-size: 12px;
}

.stat-trend.up {
  color: #67c23a;
}
.stat-trend.down {
  color: #f56c6c;
}
.stat-trend.flat {
  color: var(--text-secondary);
}

.state-card {
  padding: 24px;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

/* 图表区：左折线右饼图，与原型 2fr/1fr 一致 */
.chart-row {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: 20px;
  margin-bottom: 24px;
}

.chart-card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 24px;
  border-bottom: 1px solid #e4e7ed;
}

.card-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

.chart-filter {
  display: flex;
  gap: 8px;
}

.chart-body {
  padding: 24px;
}

.growth-body {
  position: relative;
  padding: 16px 24px 24px;
}

.growth-chart {
  height: 300px;
}

/* 加载失败 / 空数据时覆盖图表区 */
.chart-state {
  position: absolute;
  inset: 0;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
}

/* 学科分布：左饼图、右色块图例列表 */
.dist-body {
  position: relative;
  display: flex;
  flex: 1;
  gap: 16px;
  min-height: 300px;
  padding: 20px;
}

.dist-chart {
  flex: 0 0 36%;
  min-width: 120px;
}

.dist-list {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  gap: 12px;
  align-self: center;
  min-width: 0;
  max-height: 320px;
  overflow-y: auto;
}

.dist-item {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 13px;
}

.dist-swatch {
  flex-shrink: 0;
  width: 12px;
  height: 12px;
  border-radius: 3px;
}

.dist-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: #606266;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dist-count {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--text-primary);
}

/* 最近活动 */
.activity-card {
  overflow: hidden;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.user-cell {
  display: flex;
  gap: 8px;
  align-items: center;
}

.user-avatar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  font-size: 12px;
  color: #ffffff;
  background: linear-gradient(135deg, #667eea, #764ba2);
  border-radius: 50%;
}

.user-name {
  overflow: hidden;
  color: var(--text-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 响应式：与原型一致，窄屏收起网格 */
@media (max-width: 1300px) and (min-width: 1201px) {
  .dist-body {
    flex-direction: column;
  }
  .dist-chart {
    flex: 0 0 auto;
    width: 100%;
    height: 240px;
  }
  .dist-list {
    align-self: stretch;
    max-height: 200px;
  }
}

@media (max-width: 1200px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .chart-row {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .stats-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
