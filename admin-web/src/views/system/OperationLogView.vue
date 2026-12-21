<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Document, Download, Refresh, Search } from '@element-plus/icons-vue'
import {
  OPERATION_TYPE_OPTIONS,
  clearLogs,
  exportLogs,
  fetchLogDetail,
  fetchLogs,
  type OperationLogRow,
} from '@/api/log'

// 列表三态：加载中 / 失败（拦截器已提示）/ 空（empty-text 展示）
const loading = ref(false)
const list = ref<OperationLogRow[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)

// 筛选条件（点击「查询」后生效）
const filters = reactive({
  keyword: '',
  operationType: '全部' as string,
  dateRange: [] as string[],
})

const exporting = ref(false)
const clearing = ref(false)

// 详情弹窗
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailRow = ref<OperationLogRow | null>(null)

async function loadLogs() {
  loading.value = true
  try {
    const result = await fetchLogs({
      keyword: filters.keyword.trim() || undefined,
      operationType: filters.operationType,
      startDate: filters.dateRange[0] || undefined,
      endDate: filters.dateRange[1] || undefined,
      page: page.value,
      pageSize: pageSize.value,
    })
    list.value = result.list
    total.value = result.total
  } catch {
    // 业务错误提示由 http 拦截器统一弹出，此处仅保持空态
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

/** 查询：筛选条件变更后 page 重置为 1 */
function handleSearch() {
  page.value = 1
  loadLogs()
}

function handleReset() {
  filters.keyword = ''
  filters.operationType = '全部'
  filters.dateRange = []
  handleSearch()
}

function handleCurrentChange(current: number) {
  page.value = current
  loadLogs()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  page.value = 1
  loadLogs()
}

/** A-G02 打开详情弹窗（7 字段） */
async function openDetail(row: OperationLogRow) {
  detailVisible.value = true
  detailLoading.value = true
  detailRow.value = null
  try {
    detailRow.value = await fetchLogDetail(row.id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

/** A-G03 导出 CSV（原生 fetch 携带 Authorization 下载 blob） */
async function handleExport() {
  exporting.value = true
  try {
    await exportLogs()
    ElMessage.success('日志导出成功')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

/** A-G04 清空日志：二次确认（清空后仅保留本次清空的留痕记录） */
async function handleClear() {
  try {
    await ElMessageBox.confirm(
      '清空后将仅保留一条本次清空记录，确定要清空所有操作日志吗？此操作不可恢复！',
      '清空日志',
      { type: 'warning', confirmButtonText: '确定清空', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  clearing.value = true
  try {
    await clearLogs()
    ElMessage.success('操作日志已清空')
    handleSearch()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    clearing.value = false
  }
}

/** 操作类型标签配色（与原型 logs.html 的 tag 配色语义一致） */
function actionTagType(action: string): 'primary' | 'success' | 'warning' | 'danger' | 'info' {
  if (action.includes('登录')) return 'primary'
  if (/新增|创建|上传/.test(action)) return 'success'
  if (/修改|更新|编辑|禁用|启用/.test(action)) return 'warning'
  if (action.includes('删除')) return 'danger'
  return 'info'
}

onMounted(loadLogs)
</script>

<template>
  <el-card class="page-card" shadow="never">
    <div class="card-header">
      <div class="filter-bar">
        <el-input
          v-model="filters.keyword"
          class="filter-item filter-keyword"
          placeholder="搜索操作人/操作类型/对象描述"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="filters.operationType"
          class="filter-item filter-type"
          placeholder="全部操作"
          @change="handleSearch"
        >
          <el-option
            v-for="opt in OPERATION_TYPE_OPTIONS"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
        <el-date-picker
          v-model="filters.dateRange"
          class="filter-item filter-date"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          :clearable="true"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>
      <div class="header-actions">
        <el-button :icon="Download" :loading="exporting" @click="handleExport">导出日志</el-button>
        <el-button
          v-permission="'system:log_view'"
          type="danger"
          plain
          :icon="Delete"
          :loading="clearing"
          @click="handleClear"
        >
          清空日志
        </el-button>
      </div>
    </div>

    <el-table
      v-loading="loading"
      :data="list"
      class="log-table"
      empty-text="暂无操作日志"
      @row-click="openDetail"
    >
      <el-table-column prop="id" label="日志ID" width="90" />
      <el-table-column prop="username" label="操作人" min-width="110" show-overflow-tooltip />
      <el-table-column label="操作类型" min-width="130">
        <template #default="{ row }">
          <el-tag :type="actionTagType(row.action)" disable-transitions>{{ row.action }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="targetType" label="对象类型" min-width="110" show-overflow-tooltip />
      <el-table-column prop="targetName" label="对象描述" min-width="220" show-overflow-tooltip />
      <el-table-column prop="ip" label="IP地址" width="140">
        <template #default="{ row }">
          <code class="ip-cell">{{ row.ip }}</code>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="操作时间" width="170" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" :icon="Document" @click.stop="openDetail(row)">
            详情
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @current-change="handleCurrentChange"
        @size-change="handleSizeChange"
      />
    </div>

    <!-- 日志详情（A-G02 七字段） -->
    <el-dialog v-model="detailVisible" title="日志详情" width="520px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detailRow">
          <div class="detail-row"><span class="detail-label">日志ID</span><span class="detail-value">{{ detailRow.id }}</span></div>
          <div class="detail-row"><span class="detail-label">操作人</span><span class="detail-value">{{ detailRow.username }}</span></div>
          <div class="detail-row"><span class="detail-label">操作类型</span><span class="detail-value"><el-tag :type="actionTagType(detailRow.action)" disable-transitions>{{ detailRow.action }}</el-tag></span></div>
          <div class="detail-row"><span class="detail-label">对象类型</span><span class="detail-value">{{ detailRow.targetType || '—' }}</span></div>
          <div class="detail-row"><span class="detail-label">对象描述</span><span class="detail-value">{{ detailRow.targetName || '—' }}</span></div>
          <div class="detail-row"><span class="detail-label">IP地址</span><span class="detail-value"><code class="ip-cell">{{ detailRow.ip }}</code></span></div>
          <div class="detail-row"><span class="detail-label">操作时间</span><span class="detail-value">{{ detailRow.createdAt }}</span></div>
        </template>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.page-card {
  min-height: 320px;
}

.card-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.filter-keyword {
  width: 240px;
}

.filter-type {
  width: 170px;
}

.filter-date {
  max-width: 260px;
}

.header-actions {
  display: flex;
  gap: 12px;
}

.log-table {
  cursor: pointer;
}

.ip-cell {
  font-size: 12px;
  color: var(--text-secondary);
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-body {
  min-height: 120px;
}

.detail-row {
  display: flex;
  padding: 12px 0;
  border-bottom: 1px solid var(--border-light, #f2f2f2);
}

.detail-row:last-child {
  border-bottom: none;
}

.detail-label {
  width: 100px;
  flex-shrink: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.detail-value {
  font-size: 14px;
  color: var(--text-primary);
  word-break: break-all;
}
</style>
