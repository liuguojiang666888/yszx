<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Delete, Download, EditPen, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import {
  confirmCourseImport,
  createCourse,
  deleteCourse,
  downloadCourseTemplate,
  fetchCourseList,
  fetchCourseStats,
  previewCourseImport,
  updateCourse,
} from '@/api/course'
import type {
  CourseFormPayload,
  CourseItem,
  CourseStats,
  ImportPreviewResult,
} from '@/api/course'
import type { FileError } from '@/types/api'

// —— 统计卡（A-C01） ——
const stats = ref<CourseStats>({
  totalCourseCount: 0,
  totalDurationHours: 0,
  relatedSubjectCount: 0,
  subjects: [],
})

// —— 筛选与分页（A-C02） ——
// source 允许 undefined：el-select 清空时回填的是 undefined
const filters = reactive({
  keyword: '',
  subjectId: undefined as number | '' | undefined,
  source: undefined as '' | '1' | '2' | undefined,
})
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const tableData = ref<CourseItem[]>([])

let pageRequestSeq = 0

const hasActiveFilter = computed(
  () =>
    !!filters.keyword.trim() ||
    typeof filters.subjectId === 'number' ||
    filters.source === '1' ||
    filters.source === '2',
)

const emptyText = computed(() =>
  hasActiveFilter.value ? '没有找到匹配的课程' : '暂无课程数据',
)

async function loadStats() {
  try {
    stats.value = await fetchCourseStats()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

async function loadCoursePage() {
  const requestSeq = ++pageRequestSeq
  loading.value = true
  try {
    const params: Parameters<typeof fetchCourseList>[0] = {
      page: page.value,
      pageSize: pageSize.value,
    }
    const keyword = filters.keyword.trim()
    if (keyword) params.keyword = keyword
    if (typeof filters.subjectId === 'number') params.subjectId = filters.subjectId
    if (filters.source === '1' || filters.source === '2') {
      params.source = Number(filters.source) as 1 | 2
    }

    const result = await fetchCourseList(params)
    if (requestSeq !== pageRequestSeq) return
    tableData.value = result.list
    total.value = result.total
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    if (requestSeq === pageRequestSeq) loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadCoursePage()
}

function handleReset() {
  filters.keyword = ''
  filters.subjectId = ''
  filters.source = ''
  handleSearch()
}

function handleCurrentPageChange(current: number) {
  page.value = current
  loadCoursePage()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  page.value = 1
  loadCoursePage()
}

/** 展示辅助：时长转 小时:分钟（03 §4.2） */
function formatDuration(minutes: number): string {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours > 0 && rest > 0) return `${hours}小时${rest}分钟`
  if (hours > 0) return `${hours}小时`
  return `${rest}分钟`
}

/** 来源枚举映射（附录 C：1 B站 / 2 其他） */
function sourceLabel(source: number): string {
  return source === 1 ? 'B站' : '其他'
}

function sourceTagType(source: number): 'primary' | 'info' {
  return source === 1 ? 'primary' : 'info'
}

/** 所属学科展示：主学科 + 关联学科 */
function subjectText(row: CourseItem): string {
  const parts: string[] = []
  if (row.subjectName) parts.push(row.subjectName)
  for (const extra of row.extraSubjects || []) {
    if (extra.name && extra.name !== row.subjectName) parts.push(extra.name)
  }
  return parts.length ? parts.join('、') : '其他学科'
}

// —— 新增 / 编辑弹窗 ——
type CourseDialogMode = 'add' | 'edit'

const courseDialogVisible = ref(false)
const courseDialogMode = ref<CourseDialogMode>('add')
const courseFormRef = ref<FormInstance>()
const courseSubmitting = ref(false)
const editingRow = ref<CourseItem | null>(null)

const courseForm = reactive({
  name: '',
  /** '' = 其他学科（主学科为空） */
  subjectId: '' as number | '',
  extraSubjectIds: [] as number[],
  source: '1' as '1' | '2',
  durationMinutes: undefined as number | undefined,
  bvid: '',
  coverUrl: '',
  link: '',
})

const courseFormRules: FormRules = {
  name: [
    { required: true, message: '请输入课程名称', trigger: 'blur' },
    { max: 100, message: '课程名称不能超过 100 个字符', trigger: 'blur' },
  ],
  durationMinutes: [
    { required: true, message: '请输入时长', trigger: 'blur' },
  ],
  bvid: [{ validator: validateBvid, trigger: 'blur' }],
  coverUrl: [{ validator: validateHttpUrl('封面链接'), trigger: 'blur' }],
  link: [{ validator: validateHttpUrl('播放链接'), trigger: 'blur' }],
}

function validateBvid(_rule: unknown, value: string, callback: (error?: Error) => void) {
  if (value && !/^BV[0-9A-Za-z]{10}$/.test(value.trim())) {
    callback(new Error('BV号格式不正确（BV + 10 位字母数字）'))
  } else {
    callback()
  }
}

/** Element Plus 校验器签名（类型别名，返回箭头函数不再内联参数标注） */
type FieldValidator = (
  _rule: unknown,
  value: string,
  callback: (error?: Error) => void,
) => void

function validateHttpUrl(field: string): FieldValidator {
  return (_rule, value, callback) => {
    const trimmed = value?.trim()
    if (trimmed && !/^https?:\/\//.test(trimmed)) {
      callback(new Error(`${field}必须为 http(s) 链接`))
    } else if (trimmed && trimmed.length > 500) {
      callback(new Error(`${field}不能超过 500 个字符`))
    } else {
      callback()
    }
  }
}

function resetCourseForm() {
  courseForm.name = ''
  courseForm.subjectId = ''
  courseForm.extraSubjectIds = []
  courseForm.source = '1'
  courseForm.durationMinutes = undefined
  courseForm.bvid = ''
  courseForm.coverUrl = ''
  courseForm.link = ''
  editingRow.value = null
  courseFormRef.value?.clearValidate()
}

function openAddCourse() {
  courseDialogMode.value = 'add'
  resetCourseForm()
  courseDialogVisible.value = true
}

function openEditCourse(row: CourseItem) {
  courseDialogMode.value = 'edit'
  resetCourseForm()
  editingRow.value = row
  courseForm.name = row.name
  courseForm.subjectId = row.subjectId ?? ''
  courseForm.extraSubjectIds = (row.extraSubjects || []).map((item) => item.id)
  courseForm.source = row.source === 2 ? '2' : '1'
  courseForm.durationMinutes = row.durationMinutes
  courseForm.bvid = row.bvid ?? ''
  courseForm.coverUrl = row.coverUrl ?? ''
  courseForm.link = row.link ?? ''
  courseDialogVisible.value = true
}

async function submitCourseForm() {
  const valid = await courseFormRef.value?.validate().catch(() => false)
  if (!valid) return

  courseSubmitting.value = true
  try {
    const payload: CourseFormPayload = {
      name: courseForm.name.trim(),
      subjectId: typeof courseForm.subjectId === 'number' ? courseForm.subjectId : null,
      subjectIds: courseForm.extraSubjectIds,
      source: Number(courseForm.source) as 1 | 2,
      durationMinutes: courseForm.durationMinutes as number,
      bvid: courseForm.bvid.trim() || null,
      coverUrl: courseForm.coverUrl.trim() || null,
      link: courseForm.link.trim() || null,
    }
    if (courseDialogMode.value === 'add') {
      await createCourse(payload)
      ElMessage.success('课程新增成功')
    } else {
      await updateCourse(editingRow.value!.id, payload)
      ElMessage.success('课程信息已更新')
    }
    courseDialogVisible.value = false
    loadCoursePage()
    loadStats()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    courseSubmitting.value = false
  }
}

// —— 删除（A-C05） ——
async function handleDeleteCourse(row: CourseItem) {
  try {
    await ElMessageBox.confirm(`确认删除课程「${row.name}」吗？此操作不可恢复！`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteCourse(row.id)
    ElMessage.success('课程已删除')
    loadCoursePage()
    loadStats()
  } catch {
    // 30007 被路线引用的提示由 http 拦截器统一弹出
  }
}

// —— 批量导入（A-C06 ~ A-C08，两段式） ——
const importDialogVisible = ref(false)
const previewing = ref(false)
const confirming = ref(false)
const previewData = ref<ImportPreviewResult | null>(null)
const importFileErrors = ref<FileError[]>([])
const selectedFileName = ref('')

async function handleDownloadTemplate() {
  try {
    await downloadCourseTemplate()
    ElMessage.success('模板已下载')
  } catch (e) {
    ElMessage.error((e as Error).message || '模板下载失败')
  }
}

/** 选择文件后立即预览（A-C06；400+30005 时展示行级错误表） */
async function handleImportFileChange(uploadFile: { raw?: File | null }) {
  const raw = uploadFile?.raw
  if (!raw) return
  selectedFileName.value = raw.name
  previewing.value = true
  previewData.value = null
  importFileErrors.value = []
  try {
    previewData.value = await previewCourseImport(raw)
  } catch (e) {
    const err = e as { code?: number; fileErrors?: FileError[] | null }
    if (err.code === 30005 && err.fileErrors?.length) {
      importFileErrors.value = err.fileErrors
    }
  } finally {
    previewing.value = false
  }
}

async function handleConfirmImport() {
  if (!previewData.value) return
  confirming.value = true
  try {
    const result = await confirmCourseImport(previewData.value.previewToken)
    ElMessage.success(
      `导入完成：新增 ${result.createCount} 门、更新 ${result.updateCount} 门，共 ${result.totalCount} 门`,
    )
    importDialogVisible.value = false
    resetImportState()
    handleSearch()
    loadStats()
  } catch {
    // 错误提示由 http 拦截器统一弹出（token 失效 10003 等）
  } finally {
    confirming.value = false
  }
}

function resetImportState() {
  previewData.value = null
  importFileErrors.value = []
  selectedFileName.value = ''
}

function handleImportDialogClosed() {
  resetImportState()
}

function reselectFile() {
  resetImportState()
}

const importStepLabel = computed(() => {
  if (importFileErrors.value.length) return '校验失败'
  if (previewData.value) return '预览确认'
  return '上传文件'
})

onMounted(() => {
  loadStats()
  loadCoursePage()
})
</script>

<template>
  <div v-permission="'course:view'" class="course-page">
    <!-- ===== 统计卡 ×3（A-C01） ===== -->
    <div class="stats-grid">
      <div class="stat-card">
        <div class="stat-icon blue">🎬</div>
        <div class="stat-info">
          <h3>{{ stats.totalCourseCount.toLocaleString('en-US') }}</h3>
          <p>课程总数</p>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon green">⏱️</div>
        <div class="stat-info">
          <h3>{{ stats.totalDurationHours.toLocaleString('en-US') }}</h3>
          <p>总时长（小时）</p>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon orange">📚</div>
        <div class="stat-info">
          <h3>{{ stats.relatedSubjectCount }}</h3>
          <p>关联学科数</p>
        </div>
      </div>
    </div>

    <!-- 筛选区 -->
    <el-card shadow="never">
      <div class="filter-bar">
        <div class="filter-items">
          <el-input
            v-model="filters.keyword"
            placeholder="搜索课程名称 / BV号"
            clearable
            class="filter-keyword"
            :prefix-icon="Search"
            @keydown.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-select
            v-model="filters.subjectId"
            placeholder="全部学科"
            clearable
            class="filter-subject"
            @change="handleSearch"
          >
            <el-option label="全部学科" value="" />
            <el-option label="其他学科" :value="0" />
            <el-option
              v-for="subject in stats.subjects"
              :key="subject.id"
              :label="subject.name"
              :value="subject.id"
            />
          </el-select>
          <el-select
            v-model="filters.source"
            placeholder="全部来源"
            clearable
            class="filter-source"
            @change="handleSearch"
          >
            <el-option label="全部来源" value="" />
            <el-option label="B站" value="1" />
            <el-option label="其他" value="2" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </div>
        <div class="filter-actions">
          <el-button v-permission="'course:add'" @click="importDialogVisible = true">
            <el-icon class="mr-4"><Upload /></el-icon>
            导入 Excel
          </el-button>
          <el-button v-permission="'course:add'" type="primary" :icon="Plus" @click="openAddCourse">
            新增课程
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" row-key="id" stripe border :empty-text="emptyText">
        <el-table-column label="封面" width="110" align="center">
          <template #default="{ row }">
            <!-- B站图床有 Referer 防盗链（带页面 Referer 403），须 no-referrer 才能加载 -->
            <el-image
              v-if="row.coverUrl"
              :src="row.coverUrl"
              :preview-src-list="[row.coverUrl]"
              preview-teleported
              fit="cover"
              referrerpolicy="no-referrer"
              class="cover-thumb"
            >
              <template #error>
                <span class="cover-fallback">无封面</span>
              </template>
            </el-image>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="课程名称" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="course-name">{{ row.name }}</span>
          </template>
        </el-table-column>
        <el-table-column label="所属学科" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'other-subject': !row.subjectName && !row.extraSubjects?.length }">
              {{ subjectText(row) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="sourceTagType(row.source)" size="small">{{ sourceLabel(row.source) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="120" align="right">
          <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
        </el-table-column>
        <el-table-column label="BV号" width="130">
          <template #default="{ row }">
            <span v-if="row.bvid" class="bvid">{{ row.bvid }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="播放链接" width="100" align="center">
          <template #default="{ row }">
            <el-link
              v-if="row.link"
              :href="row.link"
              target="_blank"
              type="primary"
              :underline="false"
            >
              播放
            </el-link>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createdAt" width="170" />
        <el-table-column label="操作" fixed="right" width="150">
          <template #default="{ row }">
            <div class="action-btns">
              <el-button
                v-permission="'course:edit'"
                link
                type="primary"
                size="small"
                :icon="EditPen"
                @click="openEditCourse(row)"
              >
                编辑
              </el-button>
              <el-button
                v-permission="'course:delete'"
                link
                type="danger"
                size="small"
                :icon="Delete"
                @click="handleDeleteCourse(row)"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          :current-page="page"
          :page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handleCurrentPageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="courseDialogVisible"
      :title="courseDialogMode === 'add' ? '新增课程' : '编辑课程'"
      width="640px"
      destroy-on-close
      @closed="courseFormRef?.clearValidate()"
    >
      <el-form ref="courseFormRef" :model="courseForm" :rules="courseFormRules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="课程名称" prop="name">
              <el-input v-model="courseForm.name" placeholder="请输入课程名称" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属学科">
              <el-select
                v-model="courseForm.subjectId"
                placeholder="请选择主学科（清空 = 其他学科）"
                clearable
                class="full-width"
              >
                <el-option label="其他学科" value="" />
                <el-option
                  v-for="subject in stats.subjects"
                  :key="subject.id"
                  :label="subject.name"
                  :value="subject.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="关联学科">
              <el-select
                v-model="courseForm.extraSubjectIds"
                multiple
                collapse-tags
                collapse-tags-tooltip
                placeholder="额外关联（可多选）"
                class="full-width"
              >
                <el-option
                  v-for="subject in stats.subjects"
                  :key="subject.id"
                  :label="subject.name"
                  :value="subject.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源">
              <el-select v-model="courseForm.source" class="full-width">
                <el-option label="B站" value="1" />
                <el-option label="其他" value="2" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="时长（分钟）" prop="durationMinutes">
              <el-input-number
                v-model="courseForm.durationMinutes"
                :min="0"
                :max="1000000"
                :controls="false"
                placeholder="请输入时长"
                class="full-width"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="BV号" prop="bvid">
              <el-input v-model="courseForm.bvid" placeholder="选填，如 BV1Abc1234D5" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="封面链接" prop="coverUrl">
              <el-input v-model="courseForm.coverUrl" placeholder="选填，http(s) 链接" maxlength="500" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="播放链接" prop="link">
              <el-input v-model="courseForm.link" placeholder="选填，http(s) 链接" maxlength="500" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="courseDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="courseSubmitting" @click="submitCourseForm">
          {{ courseDialogMode === 'add' ? '确认新增' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 批量导入（两段式：上传 → 预览 → 确认） -->
    <el-dialog
      v-model="importDialogVisible"
      title="批量导入课程"
      width="860px"
      destroy-on-close
      @closed="handleImportDialogClosed"
    >
      <!-- 步骤提示 -->
      <el-steps :active="importFileErrors.length ? 0 : previewData ? 2 : selectedFileName ? 1 : 0" simple>
        <el-step title="上传 Excel" />
        <el-step title="预览校验" />
        <el-step title="确认入库" />
      </el-steps>

      <!-- ① 上传区（未预览时） -->
      <div v-if="!previewData && !importFileErrors.length" class="import-upload">
        <div class="import-tips">
          <p>1. 支持 .xlsx / .xls 文件，单次不超过 2000 行、5MB，取首个工作表。</p>
          <p>2. 必需列：「课程名称」「时长（分钟）」；可选列：所属学科 / 来源 / BV号 / 封面 / 播放链接（列顺序可变）。</p>
          <p>3. 「所属学科」支持逗号分隔多值，第 1 个匹配学科为主学科，其余为关联学科；名称不匹配将给出警告并归入其他学科。</p>
          <p>4. 有 BV 号按 BV 号匹配、无 BV 号按「课程名称 + 来源」匹配，命中即覆盖更新。</p>
        </div>
        <div class="import-actions">
          <el-button :icon="Download" @click="handleDownloadTemplate">下载导入模板</el-button>
          <el-upload
            :auto-upload="false"
            :show-file-list="false"
            accept=".xlsx,.xls"
            :disabled="previewing"
            :on-change="handleImportFileChange"
          >
            <el-button type="primary" :icon="Upload" :loading="previewing">
              {{ previewing ? '解析中…' : '选择 Excel 文件' }}
            </el-button>
          </el-upload>
        </div>
      </div>

      <!-- 校验失败：行级错误表（30005，整份拒绝） -->
      <div v-if="importFileErrors.length" class="import-errors">
        <el-alert
          type="error"
          :closable="false"
          show-icon
          :title="`文件校验未通过，共 ${importFileErrors.length} 处错误，已整份拒绝`"
          description="请按下列提示修正 Excel 后重新上传。"
        />
        <el-table :data="importFileErrors" size="small" border max-height="320" class="error-table">
          <el-table-column label="行号" prop="row" width="80" align="center" />
          <el-table-column label="列" prop="field" width="140" />
          <el-table-column label="错误原因" prop="reason" min-width="240" />
        </el-table>
        <div class="import-actions">
          <el-upload
            :auto-upload="false"
            :show-file-list="false"
            accept=".xlsx,.xls"
            :disabled="previewing"
            :on-change="handleImportFileChange"
          >
            <el-button type="primary" :icon="Upload" :loading="previewing">重新选择文件</el-button>
          </el-upload>
          <el-button @click="importDialogVisible = false">取消</el-button>
        </div>
      </div>

      <!-- ② 预览区 -->
      <div v-if="previewData" class="import-preview">
        <div class="preview-summary">
          <el-tag type="info" size="large">共 {{ previewData.totalCount }} 行</el-tag>
          <el-tag type="success" size="large">新增 {{ previewData.createCount }}</el-tag>
          <el-tag type="warning" size="large">覆盖更新 {{ previewData.updateCount }}</el-tag>
          <el-tag v-if="previewData.warningCount > 0" type="danger" size="large">
            警告 {{ previewData.warningCount }}
          </el-tag>
          <span class="preview-file">{{ selectedFileName }}</span>
        </div>

        <el-alert
          v-if="previewData.routeReferencedCourseCount > 0"
          type="warning"
          :closable="false"
          show-icon
          class="route-tip"
          :title="`其中 ${previewData.routeReferencedCourseCount} 门课程已被 ${previewData.routeReferencedRouteCount} 条学习路线引用`"
          description="覆盖更新只修改课程自身字段，不影响学习路线与学员完成记录。"
        />

        <el-table :data="previewData.rows" size="small" border max-height="360">
          <el-table-column label="行号" prop="row" width="70" align="center" />
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag
                :type="row.status === 'create' ? 'success' : row.status === 'update' ? 'warning' : 'danger'"
                size="small"
              >
                {{ row.status === 'create' ? '新增' : row.status === 'update' ? '覆盖更新' : '警告' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="课程名称" prop="name" min-width="200" show-overflow-tooltip />
          <el-table-column label="BV号" width="130">
            <template #default="{ row }">{{ row.bvid || '-' }}</template>
          </el-table-column>
          <el-table-column label="时长（分钟）" prop="durationMinutes" width="110" align="right" />
          <el-table-column label="警告原因" min-width="220">
            <template #default="{ row }">
              <template v-if="row.warnings?.length">
                <div v-for="(warning, index) in row.warnings" :key="index" class="warning-text">
                  {{ warning }}
                </div>
              </template>
              <span v-else>-</span>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="previewData.rowsTruncated" class="truncated-tip">
          行明细最多展示 200 行，其余已省略（不影响入库）。
        </p>

        <div class="import-actions">
          <el-button @click="reselectFile">重新选择文件</el-button>
          <el-button @click="importDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="confirming" @click="handleConfirmImport">
            确认入库（{{ previewData.totalCount }} 行）
          </el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.course-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* —— 统计卡（口径同学科页） —— */
.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  background: #ffffff;
  border-radius: 10px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 12px;
  font-size: 24px;
}

.stat-icon.blue { background: rgba(64, 158, 255, 0.12); }
.stat-icon.green { background: rgba(103, 194, 58, 0.12); }
.stat-icon.orange { background: rgba(230, 162, 60, 0.12); }

.stat-info h3 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary, #303133);
}

.stat-info p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-secondary, #909399);
}

/* —— 筛选栏 —— */
.filter-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.filter-items,
.filter-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.filter-actions {
  gap: 8px;
}

.filter-keyword {
  width: 240px;
}

.filter-subject {
  width: 170px;
}

.filter-source {
  width: 130px;
}

.mr-4 {
  margin-right: 4px;
}

/* —— 表格辅助 —— */
.course-name {
  font-weight: 600;
  color: var(--text-primary, #303133);
}

.other-subject {
  color: #909399;
}

.bvid {
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
  color: #606266;
}

.cover-thumb {
  width: 84px;
  height: 48px;
  border-radius: 8px;
  vertical-align: middle;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.08);
}

.cover-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  font-size: 12px;
  color: #c0c4cc;
  background: #f5f7fa;
}

.action-btns {
  display: flex;
  align-items: center;
  gap: 2px;
  white-space: nowrap;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.full-width {
  width: 100%;
}

/* —— 导入弹窗 —— */
.import-upload {
  padding: 8px 0 4px;
}

.import-tips {
  padding: 12px 16px;
  margin-bottom: 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

.import-tips p {
  margin: 4px 0;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
}

.import-actions {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
}

.import-errors {
  padding-top: 8px;
}

.error-table {
  margin-top: 12px;
}

.preview-summary {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.preview-file {
  font-size: 13px;
  color: #909399;
}

.route-tip {
  margin-bottom: 12px;
}

.warning-text {
  font-size: 12px;
  line-height: 1.6;
  color: #e6a23c;
}

.truncated-tip {
  margin: 8px 0 0;
  font-size: 12px;
  color: #909399;
}
</style>
