<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules,
  type TableInstance,
} from 'element-plus'
import {
  CircleCheck,
  CircleClose,
  Delete,
  EditPen,
  Key,
  Plus,
  Refresh,
  Search,
  View,
} from '@element-plus/icons-vue'
import {
  batchDeleteUsers,
  batchUpdateUserStatus,
  createUser,
  deleteUser,
  fetchUserDetail,
  fetchUserPage,
  fetchUserRoleOptions,
  resetUserPassword,
  updateUser,
} from '@/api/user'
import type { AdminUserDetail, AdminUserRow, RoleOption, UserPageQuery } from '@/api/user'
import { useUserStore } from '@/store/user'
import { useSettingStore } from '@/store/setting'

const userStore = useUserStore()
const settingStore = useSettingStore()
/** 管理员无个人头像列（A-M08）：列表统一用系统设置的默认头像，未配置时用户名首字占位 */
const defaultAvatar = computed(() => settingStore.settings?.defaultAvatar || undefined)
/** 当前登录账号：其所在行的禁用/删除不可操作（契约 30004） */
const currentUserId = userStore.adminInfo?.id

// —— 筛选与分页 ——
// roleId/status 允许 undefined：el-select 清空时回填的是 undefined
const filters = reactive({
  keyword: '',
  roleId: undefined as number | '' | undefined,
  status: undefined as '' | '1' | '0' | undefined,
})
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const tableData = ref<AdminUserRow[]>([])
const tableRef = ref<TableInstance>()
const selectedRows = ref<AdminUserRow[]>([])
const roleOptions = ref<RoleOption[]>([])

/** 分页请求序号：快速连续查询时丢弃过期响应 */
let pageRequestSeq = 0

const hasActiveFilter = computed(
  () =>
    !!filters.keyword.trim() ||
    typeof filters.roleId === 'number' ||
    filters.status === '1' ||
    filters.status === '0',
)

const emptyText = computed(() =>
  hasActiveFilter.value ? '没有找到匹配的用户' : '暂无用户数据',
)

async function loadUserPage() {
  const requestSeq = ++pageRequestSeq
  loading.value = true
  try {
    const params: UserPageQuery = { page: page.value, pageSize: pageSize.value }
    const keyword = filters.keyword.trim()
    if (keyword) params.keyword = keyword
    if (typeof filters.roleId === 'number') params.roleId = filters.roleId
    if (filters.status === '1' || filters.status === '0') {
      params.status = Number(filters.status) as 0 | 1
    }

    const result = await fetchUserPage(params)
    if (requestSeq !== pageRequestSeq) return
    tableData.value = result.list
    total.value = result.total
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    if (requestSeq === pageRequestSeq) loading.value = false
  }
}

async function loadRoleOptions() {
  try {
    roleOptions.value = await fetchUserRoleOptions()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

/** 查询/筛选变更：页码重置为 1 */
function handleSearch() {
  page.value = 1
  loadUserPage()
}

function handleReset() {
  filters.keyword = ''
  filters.roleId = ''
  filters.status = ''
  handleSearch()
}

function handleCurrentPageChange(current: number) {
  page.value = current
  loadUserPage()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  page.value = 1
  loadUserPage()
}

function handleSelectionChange(rows: AdminUserRow[]) {
  selectedRows.value = rows
}

function clearSelection() {
  tableRef.value?.clearSelection()
}

// —— 新增 / 编辑 ——
type UserDialogMode = 'add' | 'edit'

const userDialogVisible = ref(false)
const userDialogMode = ref<UserDialogMode>('add')
const userFormRef = ref<FormInstance>()
const userSubmitting = ref(false)
const editingRow = ref<AdminUserRow | null>(null)

const userForm = reactive({
  username: '',
  mobile: '',
  email: '',
  roleId: undefined as number | undefined,
  password: '',
  status: 1 as 0 | 1,
})

function validateEmail(_rule: unknown, value: string, callback: (error?: Error) => void) {
  if (value && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) {
    callback(new Error('邮箱格式不正确'))
  } else {
    callback()
  }
}

/** 新增时密码必填；编辑时留空 = 不修改密码；填写则限 6~20 位 */
function validatePassword(_rule: unknown, value: string, callback: (error?: Error) => void) {
  if (userDialogMode.value === 'add' && !value) {
    callback(new Error('请输入密码'))
  } else if (value && (value.length < 6 || value.length > 20)) {
    callback(new Error('密码长度须为 6~20 位'))
  } else {
    callback()
  }
}

const userFormRules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  mobile: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  email: [{ validator: validateEmail, trigger: 'blur' }],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [{ validator: validatePassword, trigger: 'blur' }],
}

/** 编辑内置账号时角色只读（契约：内置账号角色不可改） */
const roleSelectDisabled = computed(
  () => userDialogMode.value === 'edit' && editingRow.value?.isBuiltin === 1,
)

/** 编辑自己时不可把状态置为禁用（契约 30004） */
const statusSwitchDisabled = computed(
  () => userDialogMode.value === 'edit' && editingRow.value?.id === currentUserId,
)

/** 表单角色下拉：补入 role-options 未包含的当前角色（如超管角色），避免编辑时显示原始 id */
const formRoleOptions = computed(() => {
  const options = [...roleOptions.value]
  const current = editingRow.value
  if (current && !options.some((option) => option.id === current.roleId)) {
    options.push({ id: current.roleId, name: current.roleName, code: '' })
  }
  return options
})

function resetUserForm() {
  userForm.username = ''
  userForm.mobile = ''
  userForm.email = ''
  userForm.roleId = undefined
  userForm.password = ''
  userForm.status = 1
  editingRow.value = null
  userFormRef.value?.clearValidate()
}

function openAddUser() {
  userDialogMode.value = 'add'
  resetUserForm()
  userDialogVisible.value = true
}

function openEditUser(row: AdminUserRow) {
  userDialogMode.value = 'edit'
  resetUserForm()
  editingRow.value = row
  userForm.username = row.username
  userForm.mobile = row.mobile
  userForm.email = row.email ?? ''
  userForm.roleId = row.roleId
  userForm.password = ''
  userForm.status = row.status
  userDialogVisible.value = true
}

async function submitUserForm() {
  const valid = await userFormRef.value?.validate().catch(() => false)
  if (!valid) return

  userSubmitting.value = true
  try {
    const basePayload = {
      username: userForm.username.trim(),
      mobile: userForm.mobile.trim(),
      roleId: userForm.roleId as number,
      status: userForm.status,
      ...(userForm.email.trim() ? { email: userForm.email.trim() } : {}),
    }
    if (userDialogMode.value === 'add') {
      await createUser({ ...basePayload, password: userForm.password })
      ElMessage.success('用户新增成功')
    } else {
      await updateUser(editingRow.value!.id, {
        ...basePayload,
        ...(userForm.password ? { newPassword: userForm.password } : {}),
      })
      ElMessage.success('用户信息已更新')
    }
    userDialogVisible.value = false
    loadUserPage()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    userSubmitting.value = false
  }
}

// —— 行操作 ——
function isCurrentAccount(row: AdminUserRow) {
  return row.id === currentUserId
}

function isDeleteDisabled(row: AdminUserRow) {
  return row.isBuiltin === 1 || isCurrentAccount(row)
}

function deleteTooltip(row: AdminUserRow): string {
  if (row.isBuiltin === 1) return '内置账号不可删除'
  if (isCurrentAccount(row)) return '当前登录账号不可删除'
  return ''
}

async function handleDeleteUser(row: AdminUserRow) {
  try {
    await ElMessageBox.confirm(`确认删除用户「${row.username}」吗？此操作不可恢复！`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteUser(row.id)
    ElMessage.success('用户已删除')
    loadUserPage()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

/** 单条启用/禁用（复用 A-M04 批量接口） */
async function handleToggleStatus(row: AdminUserRow) {
  const targetStatus: 0 | 1 = row.status === 1 ? 0 : 1
  const label = targetStatus === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确认${label}用户「${row.username}」吗？`, '提示', {
      type: 'warning',
      confirmButtonText: label,
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await batchUpdateUserStatus([row.id], targetStatus)
    ElMessage.success(`用户已${label}`)
    loadUserPage()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

async function handleResetPassword(row: AdminUserRow) {
  try {
    await ElMessageBox.confirm(
      `确认重置用户「${row.username}」的密码吗？将生成一次性默认密码。`,
      '重置密码',
      { type: 'warning', confirmButtonText: '重置', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    const result = await resetUserPassword(row.id)
    const safePassword = result.defaultPassword
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
    await ElMessageBox.alert(
      `密码重置成功，默认密码为：<strong style="user-select:all">${safePassword}</strong><br/>请尽快通知用户登录后立即修改密码。`,
      '重置成功',
      { type: 'success', dangerouslyUseHTMLString: true, confirmButtonText: '我知道了' },
    )
  } catch {
    // 错误提示由 http 拦截器统一弹出（alert 关闭不进入此分支的业务失败场景）
  }
}

// —— 批量操作 ——
async function handleBatchStatus(status: 0 | 1) {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    ElMessage.warning('请先选择用户')
    return
  }
  const label = status === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确认${label}所选 ${ids.length} 个用户吗？`, '提示', {
      type: 'warning',
      confirmButtonText: label,
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await batchUpdateUserStatus(ids, status)
    ElMessage.success(`已${label} ${ids.length} 个用户`)
    clearSelection()
    loadUserPage()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

async function handleBatchDelete() {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    ElMessage.warning('请先选择用户')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认删除所选 ${ids.length} 个用户吗？此操作不可恢复！`,
      '批量删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await batchDeleteUsers(ids)
    ElMessage.success(`已删除 ${ids.length} 个用户`)
    clearSelection()
    loadUserPage()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

// —— 详情 ——
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailData = ref<AdminUserDetail | null>(null)

async function openUserDetail(row: AdminUserRow) {
  detailVisible.value = true
  detailLoading.value = true
  detailData.value = null
  try {
    detailData.value = await fetchUserDetail(row.id)
  } catch {
    detailVisible.value = false
    // 错误提示由 http 拦截器统一弹出
  } finally {
    detailLoading.value = false
  }
}

onMounted(() => {
  loadRoleOptions()
  loadUserPage()
})
</script>

<template>
  <div class="user-page">
    <!-- 筛选区 -->
    <el-card shadow="never">
      <div class="filter-bar">
        <div class="filter-items">
          <el-input
            v-model="filters.keyword"
            placeholder="搜索用户名/手机号"
            clearable
            class="filter-keyword"
            :prefix-icon="Search"
            @keydown.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-select
            v-model="filters.roleId"
            placeholder="全部角色"
            clearable
            class="filter-role"
            @change="handleSearch"
          >
            <el-option label="全部角色" value="" />
            <el-option
              v-for="option in roleOptions"
              :key="option.id"
              :label="option.name"
              :value="option.id"
            />
          </el-select>
          <el-select
            v-model="filters.status"
            placeholder="全部状态"
            clearable
            class="filter-status"
            @change="handleSearch"
          >
            <el-option label="全部状态" value="" />
            <el-option label="已启用" value="1" />
            <el-option label="已禁用" value="0" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </div>
        <div class="filter-actions">
          <el-button
            v-permission="'user:edit'"
            :icon="CircleCheck"
            :disabled="selectedRows.length === 0"
            @click="handleBatchStatus(1)"
          >
            批量启用
          </el-button>
          <el-button
            v-permission="'user:edit'"
            :icon="CircleClose"
            :disabled="selectedRows.length === 0"
            @click="handleBatchStatus(0)"
          >
            批量禁用
          </el-button>
          <el-button
            v-permission="'user:disable'"
            type="danger"
            plain
            :icon="Delete"
            :disabled="selectedRows.length === 0"
            @click="handleBatchDelete"
          >
            批量删除
          </el-button>
          <el-button v-permission="'user:add'" type="primary" :icon="Plus" @click="openAddUser">
            新增用户
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never">
      <div v-if="selectedRows.length > 0" class="batch-bar">
        <span>已选择 <strong>{{ selectedRows.length }}</strong> 项</span>
        <el-button link type="primary" @click="clearSelection">取消选择</el-button>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="tableData"
        row-key="id"
        stripe
        border
        :empty-text="emptyText"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="48" />
        <el-table-column label="用户名" min-width="150">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="26" :src="defaultAvatar">{{ row.username?.charAt(0) }}</el-avatar>
              <span>{{ row.username }}</span>
              <el-tag v-if="row.isBuiltin === 1" size="small" type="warning">内置</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="手机号" prop="mobile" width="130" />
        <el-table-column label="邮箱" min-width="200">
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" prop="roleName" width="120" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '已启用' : '已禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最后登录" width="160">
          <template #default="{ row }">{{ row.lastLoginAt || '未登录' }}</template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createdAt" width="160" />
        <el-table-column label="操作" fixed="right" width="350">
          <template #default="{ row }">
            <div class="action-btns">
              <el-button
                v-permission="'user:view'"
                link
                type="primary"
                size="small"
                :icon="View"
                @click="openUserDetail(row)"
              >
                查看
              </el-button>
              <el-button
                v-permission="'user:edit'"
                link
                type="primary"
                size="small"
                :icon="EditPen"
                @click="openEditUser(row)"
              >
                编辑
              </el-button>
              <el-button
                v-permission="'user:edit'"
                link
                size="small"
                :type="row.status === 1 ? 'danger' : 'success'"
                :icon="row.status === 1 ? CircleClose : CircleCheck"
                :disabled="isCurrentAccount(row)"
                @click="handleToggleStatus(row)"
              >
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
              <el-button
                v-permission="'user:edit'"
                link
                type="primary"
                size="small"
                :icon="Key"
                @click="handleResetPassword(row)"
              >
                重置密码
              </el-button>
              <el-tooltip
                :content="deleteTooltip(row)"
                :disabled="!deleteTooltip(row)"
                placement="top"
              >
                <span v-permission="'user:disable'">
                  <el-button
                    link
                    type="danger"
                    size="small"
                    :icon="Delete"
                    :disabled="isDeleteDisabled(row)"
                    @click="handleDeleteUser(row)"
                  >
                    删除
                  </el-button>
                </span>
              </el-tooltip>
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
      v-model="userDialogVisible"
      :title="userDialogMode === 'add' ? '新增用户' : '编辑用户'"
      width="560px"
      destroy-on-close
      @closed="userFormRef?.clearValidate()"
    >
      <el-form ref="userFormRef" :model="userForm" :rules="userFormRules" label-width="80px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="userForm.username" placeholder="请输入用户名" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="mobile">
              <el-input v-model="userForm.mobile" placeholder="请输入手机号" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="userForm.email" placeholder="请输入邮箱（选填）" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色" prop="roleId">
              <el-select
                v-model="userForm.roleId"
                placeholder="请选择角色"
                :disabled="roleSelectDisabled"
                class="full-width"
              >
                <el-option
                  v-for="option in formRoleOptions"
                  :key="option.id"
                  :label="option.name"
                  :value="option.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="userDialogMode === 'add' ? '密码' : '新密码'" prop="password">
              <el-input
                v-model="userForm.password"
                type="password"
                show-password
                maxlength="20"
                :placeholder="userDialogMode === 'add' ? '请输入密码（6~20 位）' : '留空则不修改密码'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <div class="status-field">
                <el-switch
                  v-model="userForm.status"
                  :active-value="1"
                  :inactive-value="0"
                  :disabled="statusSwitchDisabled"
                  active-text="已启用"
                  inactive-text="已禁用"
                />
                <span v-if="statusSwitchDisabled" class="form-tip">当前账号不可禁用</span>
              </div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="userDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="userSubmitting" @click="submitUserForm">
          {{ userDialogMode === 'add' ? '确认新增' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="用户详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detailData">
          <div class="detail-profile">
            <el-avatar :size="64" :src="detailData.avatarUrl ?? undefined">
              {{ detailData.username.charAt(0) }}
            </el-avatar>
            <div>
              <div class="profile-name">
                {{ detailData.username }}
                <el-tag v-if="detailData.isBuiltin === 1" size="small" type="warning">
                  内置账号
                </el-tag>
              </div>
              <div class="profile-tags">
                <el-tag size="small">{{ detailData.roleName }}</el-tag>
                <el-tag size="small" :type="detailData.status === 1 ? 'success' : 'info'">
                  {{ detailData.status === 1 ? '已启用' : '已禁用' }}
                </el-tag>
              </div>
            </div>
          </div>

          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="手机号">{{ detailData.mobile }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detailData.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">
              {{ detailData.createdAt }}
            </el-descriptions-item>
            <el-descriptions-item label="最后登录">
              {{ detailData.lastLoginAt || '未登录' }}
            </el-descriptions-item>
          </el-descriptions>

          <h4 class="detail-section-title">最近操作</h4>
          <el-table
            :data="detailData.recentOperations"
            size="small"
            border
            empty-text="暂无操作记录"
          >
            <el-table-column label="时间" prop="createdAt" width="170" />
            <el-table-column label="操作类型" prop="action" width="140" />
            <el-table-column label="对象" prop="targetName" min-width="120" />
            <el-table-column label="描述" prop="targetType" min-width="120" />
          </el-table>
        </template>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.user-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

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
  width: 220px;
}

.filter-role {
  width: 170px;
}

.filter-status {
  width: 140px;
}

.batch-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 16px;
  margin-bottom: 12px;
  background: #ecf5ff;
  border-radius: 6px;
  font-size: 14px;
  color: #606266;
}

.batch-bar strong {
  color: #409eff;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 6px;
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

.status-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.form-tip {
  font-size: 12px;
  color: #909399;
}

.detail-body {
  min-height: 200px;
}

.detail-profile {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
  padding: 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

.profile-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

.profile-tags {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}

.detail-section-title {
  margin: 20px 0 10px;
  padding-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
  border-bottom: 1px solid #e4e7ed;
}
</style>
