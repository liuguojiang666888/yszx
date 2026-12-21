<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  createStage,
  createSubject,
  deleteStage,
  deleteSubject,
  fetchSubjectList,
  fetchSubjectStats,
  moveStage,
  moveSubject,
  updateStage,
  updateStageStatus,
  updateSubject,
} from '@/api/subject'
import type { SortMove, StageItem, SubjectCard, SubjectStats } from '@/api/subject'

// —— 学科卡片可选主题色（取自原型 subjectColors，去重后 10 色） ——
const SUBJECT_COLORS = [
  '#667eea',
  '#4facfe',
  '#43e97b',
  '#fa709a',
  '#a18cd1',
  '#ff758c',
  '#20c997',
  '#f093fb',
  '#f5576c',
  '#ff9a9e',
]

// —— 统计卡与列表（A-S01 + A-S02，写操作成功后统一重拉） ——
const loading = ref(false)
const stats = ref<SubjectStats>({
  totalSubjectCount: 0,
  hasStageSubjectCount: 0,
  stageCount: 0,
  questionCount: 0,
})
const subjects = ref<SubjectCard[]>([])

async function loadData() {
  loading.value = true
  try {
    const [statResult, listResult] = await Promise.all([fetchSubjectStats(), fetchSubjectList()])
    stats.value = statResult
    subjects.value = listResult
  } catch {
    // 业务错误提示由 http 拦截器统一弹出
  } finally {
    loading.value = false
  }
}

/** 千分位格式化（题目总数等） */
function formatCount(value: number): string {
  return value.toLocaleString('en-US')
}

// —— 颜色工具（对齐原型 hexToRgba / adjustColor） ——
function normalizeHex(hex: string): string | null {
  if (!hex) return null
  let value = hex.replace('#', '')
  if (value.length === 3) {
    value = value[0] + value[0] + value[1] + value[1] + value[2] + value[2]
  }
  if (value.length !== 6 || /[^0-9a-fA-F]/.test(value)) return null
  return value
}

/** 主题色 → rgba 字符串（图标底色） */
function hexToRgba(hex: string, alpha: number): string {
  const value = normalizeHex(hex)
  if (!value) return `rgba(102,126,234,${alpha})`
  const r = parseInt(value.substring(0, 2), 16)
  const g = parseInt(value.substring(2, 4), 16)
  const b = parseInt(value.substring(4, 6), 16)
  return `rgba(${r},${g},${b},${alpha})`
}

/** 主题色明暗调整（卡片顶部渐变色带） */
function adjustColor(hex: string, amount: number): string {
  const value = normalizeHex(hex)
  if (!value) return '#5566cc'
  const r = Math.max(0, Math.min(255, parseInt(value.substring(0, 2), 16) + amount))
  const g = Math.max(0, Math.min(255, parseInt(value.substring(2, 4), 16) + amount))
  const b = Math.max(0, Math.min(255, parseInt(value.substring(4, 6), 16) + amount))
  return `#${((1 << 24) + (r << 16) + (g << 8) + b).toString(16).slice(1)}`
}

/** 卡片色带渐变 */
function accentStyle(themeColor: string): string {
  return `linear-gradient(135deg, ${themeColor}, ${adjustColor(themeColor, -20)})`
}

// —— 学科新增 / 编辑弹窗 ——
type SubjectDialogMode = 'add' | 'edit'

const subjectDialogVisible = ref(false)
const subjectDialogMode = ref<SubjectDialogMode>('add')
const subjectFormRef = ref<FormInstance>()
const subjectSubmitting = ref(false)
const editingSubject = ref<SubjectCard | null>(null)

const subjectForm = reactive({
  name: '',
  icon: '',
  description: '',
  themeColor: SUBJECT_COLORS[0],
})

const subjectFormRules: FormRules = {
  name: [
    { required: true, message: '请输入学科名称', trigger: 'blur' },
    { max: 50, message: '学科名称不能超过 50 个字符', trigger: 'blur' },
  ],
  icon: [{ max: 10, message: '图标不能超过 10 个字符', trigger: 'blur' }],
  description: [{ max: 255, message: '学科描述不能超过 255 个字符', trigger: 'blur' }],
}

/** 排序号仅展示：契约入参不含 sortOrder，实际排序由上移/下移控制 */
const sortDisplayValue = computed(() =>
  subjectDialogMode.value === 'edit'
    ? String(editingSubject.value?.sortOrder ?? '')
    : String(subjects.value.length + 1),
)

function resetSubjectForm() {
  subjectForm.name = ''
  subjectForm.icon = ''
  subjectForm.description = ''
  subjectForm.themeColor = SUBJECT_COLORS[0]
  editingSubject.value = null
  subjectFormRef.value?.clearValidate()
}

function openAddSubject() {
  subjectDialogMode.value = 'add'
  resetSubjectForm()
  subjectDialogVisible.value = true
}

function openEditSubject(subject: SubjectCard) {
  subjectDialogMode.value = 'edit'
  resetSubjectForm()
  editingSubject.value = subject
  subjectForm.name = subject.name
  subjectForm.icon = subject.icon
  subjectForm.description = subject.description
  subjectForm.themeColor = subject.themeColor || SUBJECT_COLORS[0]
  subjectDialogVisible.value = true
}

async function submitSubjectForm() {
  const valid = await subjectFormRef.value?.validate().catch(() => false)
  if (!valid) return

  subjectSubmitting.value = true
  try {
    const payload = {
      name: subjectForm.name.trim(),
      icon: subjectForm.icon.trim(),
      description: subjectForm.description.trim(),
      themeColor: subjectForm.themeColor,
    }
    if (subjectDialogMode.value === 'add') {
      await createSubject(payload)
      ElMessage.success('学科已新增')
    } else {
      await updateSubject(editingSubject.value!.id, payload)
      ElMessage.success('学科已保存')
    }
    subjectDialogVisible.value = false
    await loadData()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    subjectSubmitting.value = false
  }
}

// —— 学科排序 / 删除 ——
async function handleMoveSubject(subject: SubjectCard, move: SortMove) {
  try {
    await moveSubject(subject.id, move)
    ElMessage.success('排序已更新')
    await loadData()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

async function handleDeleteSubject(subject: SubjectCard) {
  const stageCount = subject.stages.length
  const questionCount = subject.questionCount
  let message: string
  if (stageCount > 0 && questionCount > 0) {
    message = `学科「${subject.name}」下有 ${stageCount} 个阶段和 ${formatCount(questionCount)} 道题目，删除后相关阶段和题目数据将失去归属。确定要删除吗？`
  } else if (stageCount > 0) {
    message = `学科「${subject.name}」下有 ${stageCount} 个阶段，删除后阶段将被移除。确定要删除吗？`
  } else {
    message = `确定要删除学科「${subject.name}」吗？此操作不可撤销。`
  }
  try {
    await ElMessageBox.confirm(message, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteSubject(subject.id)
    ElMessage.success('已删除')
    await loadData()
  } catch {
    // 关联不可删（30007）等由 http 拦截器弹出具体原因
  }
}

// —— 阶段内联表单（新增 / 编辑，全局同时仅一个） ——
const inlineForm = ref<{ mode: 'add' | 'edit'; subjectId: number; stageId: number | null } | null>(
  null,
)
const inlineName = ref('')
const inlineIcon = ref('')
const inlineSubmitting = ref(false)

function openAddStageInline(subjectId: number) {
  inlineForm.value = { mode: 'add', subjectId, stageId: null }
  inlineName.value = ''
  inlineIcon.value = ''
}

function openEditStageInline(subjectId: number, stage: StageItem) {
  inlineForm.value = { mode: 'edit', subjectId, stageId: stage.id }
  inlineName.value = stage.name
  inlineIcon.value = stage.icon ?? ''
}

function cancelInlineForm() {
  inlineForm.value = null
}

function isStageAdding(subjectId: number): boolean {
  return inlineForm.value?.mode === 'add' && inlineForm.value.subjectId === subjectId
}

function isStageEditing(subjectId: number, stageId: number): boolean {
  return (
    inlineForm.value?.mode === 'edit' &&
    inlineForm.value.subjectId === subjectId &&
    inlineForm.value.stageId === stageId
  )
}

async function submitInlineForm() {
  const form = inlineForm.value
  if (!form || inlineSubmitting.value) return
  const name = inlineName.value.trim()
  if (!name) {
    ElMessage.warning('请输入阶段名称')
    return
  }
  // 图标留空时兜底 📁（与原型一致）
  const icon = inlineIcon.value.trim() || '📁'

  inlineSubmitting.value = true
  try {
    if (form.mode === 'add') {
      await createStage(form.subjectId, { name, icon })
      ElMessage.success('阶段已添加')
    } else {
      await updateStage(form.subjectId, form.stageId as number, { name, icon })
      ElMessage.success('阶段已保存')
    }
    inlineForm.value = null
    await loadData()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    inlineSubmitting.value = false
  }
}

// —— 阶段排序 / 启停 / 删除 ——
async function handleMoveStage(subject: SubjectCard, stage: StageItem, move: SortMove) {
  try {
    await moveStage(subject.id, stage.id, move)
    ElMessage.success('排序已更新')
    await loadData()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

async function handleToggleStageStatus(subjectId: number, stage: StageItem, value: number) {
  const target: 1 | 0 = value === 1 ? 1 : 0
  const origin = stage.status
  stage.status = target // 乐观更新，开关即时反馈
  try {
    await updateStageStatus(subjectId, stage.id, target)
    ElMessage.success(target === 1 ? '阶段已启用' : '阶段已停用')
    await loadData()
  } catch {
    stage.status = origin
    // 错误提示由 http 拦截器统一弹出
  }
}

async function handleDeleteStage(subject: SubjectCard, stage: StageItem) {
  const message =
    stage.questionCount > 0
      ? `阶段「${stage.name}」下有 ${stage.questionCount} 道关联题目，删除后题目将失去阶段归属。确定要删除吗？`
      : `确定要删除阶段「${stage.name}」吗？此操作不可撤销。`
  try {
    await ElMessageBox.confirm(message, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteStage(subject.id, stage.id)
    ElMessage.success('已删除')
    await loadData()
  } catch {
    // 有关联题目（30007）由 http 拦截器弹出具体原因
  }
}

onMounted(() => {
  loadData()
})
</script>

<template>
  <div v-permission="'subject:view'" class="subject-page">
    <!-- ===== 统计卡 ×4 ===== -->
    <div class="stats-grid">
      <div class="stat-card">
        <div class="stat-icon blue">🎓</div>
        <div class="stat-info">
          <h3>{{ stats.totalSubjectCount }}</h3>
          <p>总学科数</p>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon green">📂</div>
        <div class="stat-info">
          <h3>{{ stats.hasStageSubjectCount }}</h3>
          <p>有阶段的学科</p>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon orange">📁</div>
        <div class="stat-info">
          <h3>{{ stats.stageCount }}</h3>
          <p>阶段总数</p>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon purple">📝</div>
        <div class="stat-info">
          <h3>{{ formatCount(stats.questionCount) }}</h3>
          <p>题目总数</p>
        </div>
      </div>
    </div>

    <!-- ===== 学科卡片网格 ===== -->
    <div v-loading="loading" class="subjects-grid">
      <div v-for="(subject, index) in subjects" :key="subject.id" class="subject-card">
        <!-- 顶部色带 -->
        <div class="subject-card-accent" :style="{ background: accentStyle(subject.themeColor) }" />

        <!-- 卡片头部 -->
        <div class="subject-card-header">
          <div class="subject-card-info">
            <div class="subject-icon" :style="{ background: hexToRgba(subject.themeColor, 0.12) }">
              {{ subject.icon }}
            </div>
            <div class="subject-meta">
              <div class="subject-name">
                {{ subject.name }}
                <span class="sort-badge" title="排序号">第{{ index + 1 }}位</span>
              </div>
              <div class="subject-desc">{{ subject.description }}</div>
            </div>
          </div>
          <div class="subject-card-actions">
            <button
              v-permission="'subject:edit'"
              type="button"
              class="btn-icon"
              title="上移"
              :disabled="index === 0"
              @click="handleMoveSubject(subject, 'up')"
            >
              ⬆️
            </button>
            <button
              v-permission="'subject:edit'"
              type="button"
              class="btn-icon"
              title="下移"
              :disabled="index === subjects.length - 1"
              @click="handleMoveSubject(subject, 'down')"
            >
              ⬇️
            </button>
            <button
              v-permission="'subject:edit'"
              type="button"
              class="btn-icon"
              title="编辑学科"
              @click="openEditSubject(subject)"
            >
              ✏️
            </button>
            <button
              v-permission="'subject:delete'"
              type="button"
              class="btn-icon danger"
              title="删除学科"
              @click="handleDeleteSubject(subject)"
            >
              🗑️
            </button>
          </div>
        </div>

        <!-- 卡片统计 -->
        <div class="subject-card-stats">
          <div class="subject-stat">
            🎬 课程 <span class="subject-stat-value">{{ subject.courseCount }}</span>
          </div>
          <div class="subject-stat">
            🗺️ 路线 <span class="subject-stat-value">{{ subject.routeCount }}</span>
          </div>
          <div class="subject-stat">
            📝 题目 <span class="subject-stat-value">{{ formatCount(subject.questionCount) }}</span>
          </div>
        </div>

        <!-- 阶段列表 -->
        <div class="subject-card-body">
          <div class="catalogs-section-title">
            <span>阶段</span>
            <span class="count">{{ subject.stages.length }}</span>
          </div>

          <div
            v-if="subject.stages.length > 0 || isStageAdding(subject.id)"
            class="catalog-list"
          >
            <template v-for="(stage, stageIndex) in subject.stages" :key="stage.id">
              <!-- 阶段编辑内联表单 -->
              <div
                v-if="isStageEditing(subject.id, stage.id)"
                class="catalog-item catalog-inline-form inline-edit"
              >
                <input
                  v-model="inlineIcon"
                  class="inline-icon-input"
                  placeholder="图标"
                  maxlength="10"
                  @keydown.enter="submitInlineForm"
                />
                <input
                  v-model="inlineName"
                  class="inline-name-input"
                  placeholder="阶段名称"
                  maxlength="50"
                  @keydown.enter="submitInlineForm"
                />
                <div class="inline-btns">
                  <el-button
                    size="small"
                    type="primary"
                    :loading="inlineSubmitting"
                    @click="submitInlineForm"
                  >
                    保存
                  </el-button>
                  <el-button size="small" @click="cancelInlineForm">取消</el-button>
                </div>
              </div>

              <!-- 阶段行 -->
              <div v-else class="catalog-item">
                <span class="catalog-item-icon">{{ stage.icon || '📁' }}</span>
                <div class="catalog-item-info">
                  <div class="catalog-item-name">
                    {{ stage.name }}
                    <span class="sort-badge-sm" title="排序号">{{ stage.sortOrder }}</span>
                  </div>
                  <div class="catalog-item-count">{{ stage.questionCount }} 道题目</div>
                </div>
                <div class="catalog-item-actions">
                  <button
                    v-permission="'subject:edit'"
                    type="button"
                    class="catalog-sm-btn"
                    title="上移"
                    :disabled="stageIndex === 0"
                    @click="handleMoveStage(subject, stage, 'up')"
                  >
                    ⬆️
                  </button>
                  <button
                    v-permission="'subject:edit'"
                    type="button"
                    class="catalog-sm-btn"
                    title="下移"
                    :disabled="stageIndex === subject.stages.length - 1"
                    @click="handleMoveStage(subject, stage, 'down')"
                  >
                    ⬇️
                  </button>
                  <el-switch
                    v-permission="'subject:edit'"
                    class="stage-switch"
                    title="启用/停用"
                    :model-value="stage.status"
                    :active-value="1"
                    :inactive-value="0"
                    size="small"
                    @change="(value: number | string | boolean) =>
                      handleToggleStageStatus(subject.id, stage, Number(value))"
                  />
                  <button
                    v-permission="'subject:edit'"
                    type="button"
                    class="catalog-sm-btn"
                    title="编辑"
                    @click="openEditStageInline(subject.id, stage)"
                  >
                    ✏️
                  </button>
                  <button
                    v-permission="'subject:delete'"
                    type="button"
                    class="catalog-sm-btn danger"
                    title="删除"
                    @click="handleDeleteStage(subject, stage)"
                  >
                    🗑️
                  </button>
                </div>
              </div>
            </template>

            <!-- 新增阶段内联表单 -->
            <div
              v-if="isStageAdding(subject.id)"
              class="catalog-item catalog-inline-form inline-add"
            >
              <input
                v-model="inlineIcon"
                class="inline-icon-input"
                placeholder="图标"
                maxlength="10"
                @keydown.enter="submitInlineForm"
              />
              <input
                v-model="inlineName"
                class="inline-name-input"
                placeholder="阶段名称"
                maxlength="50"
                @keydown.enter="submitInlineForm"
              />
              <div class="inline-btns">
                <el-button
                  size="small"
                  type="primary"
                  :loading="inlineSubmitting"
                  @click="submitInlineForm"
                >
                  确定
                </el-button>
                <el-button size="small" @click="cancelInlineForm">取消</el-button>
              </div>
            </div>
          </div>

          <div v-else class="empty-catalogs">暂无阶段，点击下方按钮添加</div>

          <button
            v-permission="'subject:add'"
            type="button"
            class="add-catalog-btn"
            @click="openAddStageInline(subject.id)"
          >
            + 添加阶段
          </button>
        </div>
      </div>

      <!-- 空态提示 -->
      <div v-if="!loading && subjects.length === 0" class="empty-grid-tip">
        暂无学科数据，点击「新增学科」创建第一个学科
      </div>

      <!-- 末尾「新增学科」虚线卡片 -->
      <button
        v-permission="'subject:add'"
        type="button"
        class="add-subject-card"
        @click="openAddSubject"
      >
        <span class="plus-icon">＋</span>
        <span class="add-label">新增学科</span>
        <span class="add-hint">点击创建新学科</span>
      </button>
    </div>

    <!-- ===== 新增 / 编辑学科弹窗 ===== -->
    <el-dialog
      v-model="subjectDialogVisible"
      :title="subjectDialogMode === 'add' ? '新增学科' : '编辑学科'"
      width="560px"
      destroy-on-close
      @closed="subjectFormRef?.clearValidate()"
    >
      <el-form
        ref="subjectFormRef"
        :model="subjectForm"
        :rules="subjectFormRules"
        label-width="90px"
      >
        <el-form-item label="学科名称" prop="name">
          <el-input
            v-model="subjectForm.name"
            placeholder="请输入学科名称"
            maxlength="50"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="学科图标" prop="icon">
          <el-input v-model="subjectForm.icon" placeholder="例如：☕、🌐、🐍" maxlength="10" />
          <div class="form-hint">请输入一个 Emoji 作为学科图标</div>
        </el-form-item>
        <el-form-item label="学科描述" prop="description">
          <el-input
            v-model="subjectForm.description"
            type="textarea"
            :rows="3"
            placeholder="请输入学科描述"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input :model-value="sortDisplayValue" disabled />
          <div class="form-hint">排序由卡片上的「上移 / 下移」控制，此处仅展示</div>
        </el-form-item>
        <el-form-item label="主题颜色" prop="themeColor">
          <div class="color-options">
            <div
              v-for="color in SUBJECT_COLORS"
              :key="color"
              class="color-option"
              :class="{ selected: subjectForm.themeColor.toLowerCase() === color.toLowerCase() }"
              :style="{ background: color }"
              :title="color"
              @click="subjectForm.themeColor = color"
            />
          </div>
          <div class="custom-color-row">
            <span class="form-hint">自定义：</span>
            <el-color-picker
              :model-value="subjectForm.themeColor"
              @update:model-value="
                (value: string | null) => {
                  if (value) subjectForm.themeColor = value
                }
              "
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subjectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="subjectSubmitting" @click="submitSubjectForm">
          {{ subjectDialogMode === 'add' ? '确认新增' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.subject-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

/* ===== 统计卡 ===== */
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
}

.stat-card {
  background: #fff;
  border-radius: 12px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  flex-shrink: 0;
}

.stat-icon.blue {
  background: rgba(64, 158, 255, 0.1);
}
.stat-icon.green {
  background: rgba(103, 194, 58, 0.1);
}
.stat-icon.orange {
  background: rgba(230, 162, 60, 0.1);
}
.stat-icon.purple {
  background: rgba(114, 69, 209, 0.1);
}

.stat-info h3 {
  font-size: 28px;
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 4px;
}

.stat-info p {
  font-size: 13px;
  color: var(--text-secondary);
  margin: 0;
}

/* ===== 学科卡片网格 ===== */
.subjects-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(380px, 1fr));
  gap: 24px;
  align-content: start;
  min-height: 200px;
}

.empty-grid-tip {
  grid-column: 1 / -1;
  text-align: center;
  padding: 32px 0 8px;
  color: var(--text-secondary);
  font-size: 14px;
}

/* ===== 新增学科虚线卡片 ===== */
.add-subject-card {
  min-height: 220px;
  border: 2px dashed #dcdfe6;
  border-radius: 14px;
  background: transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  cursor: pointer;
  color: #909399;
  font-family: inherit;
  transition: all 0.25s ease;
}

.add-subject-card:hover {
  border-color: #409eff;
  color: #409eff;
  background: rgba(64, 158, 255, 0.04);
}

.add-subject-card .plus-icon {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: #f5f7fa;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  line-height: 1;
  transition: all 0.25s ease;
}

.add-subject-card:hover .plus-icon {
  background: rgba(64, 158, 255, 0.12);
}

.add-subject-card .add-label {
  font-size: 15px;
  font-weight: 600;
}

.add-subject-card .add-hint {
  font-size: 12px;
  color: #c0c4cc;
}

/* ===== 学科卡片 ===== */
.subject-card {
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  overflow: hidden;
  transition: all 0.3s ease;
  display: flex;
  flex-direction: column;
}

.subject-card:hover {
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
}

.subject-card-accent {
  height: 6px;
  width: 100%;
}

.subject-card-header {
  padding: 20px 24px 0;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.subject-card-info {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.subject-icon {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  flex-shrink: 0;
}

.subject-meta {
  flex: 1;
  min-width: 0;
}

.subject-name {
  font-size: 18px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 4px;
}

.subject-desc {
  font-size: 13px;
  color: #909399;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.subject-card-actions {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
  margin-left: 8px;
}

.subject-card-actions .btn-icon {
  width: 32px;
  height: 32px;
  border: none;
  background: #f5f7fa;
  border-radius: 8px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  color: #909399;
  transition: all 0.2s;
  padding: 0;
}

.subject-card-actions .btn-icon:hover:not(:disabled) {
  background: #e8eaed;
  color: #303133;
}

.subject-card-actions .btn-icon:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.subject-card-actions .btn-icon.danger:hover:not(:disabled) {
  background: rgba(245, 108, 108, 0.1);
  color: #f56c6c;
}

.subject-card-stats {
  display: flex;
  gap: 24px;
  padding: 16px 24px;
  margin-top: 12px;
}

.subject-stat {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #909399;
}

.subject-stat-value {
  font-weight: 700;
  color: #606266;
}

/* ===== 阶段列表区域 ===== */
.subject-card-body {
  padding: 0 24px 20px;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.catalogs-section-title {
  font-size: 13px;
  font-weight: 600;
  color: #909399;
  padding: 12px 0 8px;
  border-top: 1px solid #f0f2f5;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.catalogs-section-title .count {
  background: #f0f2f5;
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 500;
  color: #909399;
}

.catalog-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.catalog-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: #f8f9fb;
  border-radius: 10px;
  transition: all 0.2s;
}

.catalog-item:hover {
  background: #f0f2f5;
}

.catalog-item-icon {
  font-size: 18px;
  flex-shrink: 0;
}

.catalog-item-info {
  flex: 1;
  min-width: 0;
}

.catalog-item-name {
  font-size: 14px;
  font-weight: 500;
  color: var(--text-primary);
}

.catalog-item-count {
  font-size: 12px;
  color: #909399;
}

.sort-badge {
  display: inline-block;
  font-size: 11px;
  font-weight: 500;
  color: #909399;
  background: #f4f4f5;
  padding: 1px 6px;
  border-radius: 4px;
  margin-left: 6px;
  vertical-align: middle;
}

.sort-badge-sm {
  display: inline-block;
  font-size: 10px;
  font-weight: 500;
  color: #909399;
  background: #f4f4f5;
  padding: 0 4px;
  border-radius: 3px;
  margin-left: 4px;
  vertical-align: middle;
}

.catalog-item-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.catalog-sm-btn {
  width: 28px;
  height: 28px;
  border: none;
  background: transparent;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  color: #909399;
  transition: all 0.15s;
  padding: 0;
}

.catalog-sm-btn:hover:not(:disabled) {
  background: #e8eaed;
  color: #303133;
}

.catalog-sm-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.catalog-sm-btn.danger:hover:not(:disabled) {
  background: rgba(245, 108, 108, 0.1);
  color: #f56c6c;
}

.stage-switch {
  --el-switch-on-color: #67c23a;
}

/* ===== 添加阶段按钮 ===== */
.add-catalog-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  padding: 10px;
  border: 1.5px dashed #dcdfe6;
  border-radius: 10px;
  background: transparent;
  color: #909399;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  margin-top: 8px;
}

.add-catalog-btn:hover {
  border-color: #409eff;
  color: #409eff;
  background: rgba(64, 158, 255, 0.04);
}

.empty-catalogs {
  text-align: center;
  padding: 20px 0 4px;
  color: #c0c4cc;
  font-size: 13px;
}

/* ===== 阶段内联表单 ===== */
.catalog-inline-form {
  gap: 8px;
}

.catalog-inline-form.inline-add {
  background: #ecf5ff;
}

.catalog-inline-form.inline-edit {
  background: #fdf6ec;
}

.catalog-inline-form:hover {
  background: inherit;
}

.inline-icon-input {
  width: 48px;
  height: 32px;
  text-align: center;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  font-size: 16px;
  outline: none;
  flex-shrink: 0;
  box-sizing: border-box;
  padding: 0;
}

.inline-name-input {
  flex: 1;
  min-width: 0;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  font-size: 13px;
  outline: none;
  box-sizing: border-box;
}

.inline-icon-input:focus,
.inline-name-input:focus {
  border-color: #409eff;
}

.inline-btns {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

/* ===== 弹窗表单 ===== */
.form-hint {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  width: 100%;
}

.color-options {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.color-option {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  border: 2.5px solid transparent;
  cursor: pointer;
  transition: all 0.2s;
  box-sizing: border-box;
}

.color-option:hover {
  transform: scale(1.1);
}

.color-option.selected {
  border-color: #303133;
  transform: scale(1.15);
}

.custom-color-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
}

/* ===== 响应式 ===== */
@media (max-width: 1100px) {
  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 860px) {
  .subjects-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .stats-grid {
    grid-template-columns: 1fr;
  }
}
</style>
