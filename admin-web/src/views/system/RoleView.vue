<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules, type TreeInstance } from 'element-plus'
import { Delete, Plus, Setting } from '@element-plus/icons-vue'
import {
  createRole,
  deleteRole,
  fetchPermissionTree,
  fetchRoleList,
  updateRolePermissions,
} from '@/api/role'
import type { RoleCard } from '@/api/role'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
/** 本组接口仅超级管理员可用（后端校验 roleCode，非超管 403），非超管只展示空态 */
const isSuperAdmin = computed(() => userStore.adminInfo?.roleCode === 'super_admin')

// —— 角色列表 ——
const rolesLoading = ref(false)
const roles = ref<RoleCard[]>([])

async function loadRoles() {
  rolesLoading.value = true
  try {
    roles.value = await fetchRoleList()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    rolesLoading.value = false
  }
}

// —— 新增角色 ——
const roleDialogVisible = ref(false)
const roleFormRef = ref<FormInstance>()
const roleSubmitting = ref(false)
const roleForm = reactive({
  name: '',
  code: '',
  description: '',
})

const roleFormRules: FormRules = {
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    {
      pattern: /^[a-z][a-z0-9_]*$/,
      message: '小写字母开头，仅可包含小写字母、数字与下划线',
      trigger: 'blur',
    },
  ],
}

function openAddRole() {
  roleForm.name = ''
  roleForm.code = ''
  roleForm.description = ''
  roleFormRef.value?.clearValidate()
  roleDialogVisible.value = true
}

async function submitRoleForm() {
  const valid = await roleFormRef.value?.validate().catch(() => false)
  if (!valid) return

  roleSubmitting.value = true
  try {
    const name = roleForm.name.trim()
    await createRole({
      name,
      code: roleForm.code.trim(),
      ...(roleForm.description.trim() ? { description: roleForm.description.trim() } : {}),
    })
    ElMessage.success(`角色「${name}」创建成功`)
    roleDialogVisible.value = false
    loadRoles()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    roleSubmitting.value = false
  }
}

// —— 删除角色 ——
async function handleDeleteRole(role: RoleCard) {
  try {
    await ElMessageBox.confirm(`确定要删除角色「${role.name}」吗？此操作不可撤销！`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteRole(role.id)
    ElMessage.success(`角色「${role.name}」已删除`)
    loadRoles()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  }
}

// —— 权限配置 ——
interface PermissionTreeNode {
  id: number
  label: string
  children?: PermissionTreeNode[]
  isLeaf?: boolean
}

const permDialogVisible = ref(false)
const permLoading = ref(false)
const permSaving = ref(false)
const permTreeRef = ref<TreeInstance>()
const permTreeData = ref<PermissionTreeNode[]>([])
const permEditingRole = ref<RoleCard | null>(null)
/** 叶子权限 id 集合：提交时据此过滤掉组节点（半选/全选的父节点都不提交） */
let leafPermissionIds = new Set<number>()
/** 显式声明节点字段：默认 props 不含 isLeaf */
const treeNodeProps = { label: 'label', children: 'children', isLeaf: 'isLeaf' }

async function openPermDialog(role: RoleCard) {
  permEditingRole.value = role
  permTreeData.value = []
  leafPermissionIds = new Set()
  permDialogVisible.value = true
  permLoading.value = true
  try {
    const groups = await fetchPermissionTree(role.id)
    // 组节点不设 checked，仅叶子回填；父子勾选态由 el-tree 联动推导
    permTreeData.value = groups.map((group) => ({
      id: group.id,
      label: group.name,
      children: group.permissions.map((permission) => ({
        id: permission.id,
        label: permission.name,
        isLeaf: true,
      })),
    }))
    leafPermissionIds = new Set(groups.flatMap((group) => group.permissions.map((p) => p.id)))
    const checkedLeafIds = groups.flatMap((group) =>
      group.permissions.filter((p) => p.checked).map((p) => p.id),
    )
    await nextTick()
    permTreeRef.value?.setCheckedKeys(checkedLeafIds)
  } catch {
    permDialogVisible.value = false
    // 错误提示由 http 拦截器统一弹出
  } finally {
    permLoading.value = false
  }
}

async function saveRolePermissions() {
  if (!permEditingRole.value) return
  const role = permEditingRole.value
  try {
    await ElMessageBox.confirm(`确认保存角色「${role.name}」的权限配置吗？`, '保存确认', {
      type: 'warning',
      confirmButtonText: '保存',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }

  // 只提交叶子权限 id（全量覆盖）；半选父节点不在勾选键中，全选父节点会被集合过滤
  const checkedKeys = permTreeRef.value?.getCheckedKeys(false) ?? []
  const permissionIds = checkedKeys.map(Number).filter((id) => leafPermissionIds.has(id))

  permSaving.value = true
  try {
    await updateRolePermissions(role.id, permissionIds)
    ElMessage.success(`角色「${role.name}」权限更新成功`)
    permDialogVisible.value = false
    loadRoles()
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    permSaving.value = false
  }
}

onMounted(() => {
  if (!isSuperAdmin.value) return
  loadRoles()
})
</script>

<template>
  <div class="role-page">
    <!-- 非超级管理员：本页接口后端一律 403，仅展示空态 -->
    <el-empty v-if="!isSuperAdmin" description="仅超级管理员可访问" />

    <template v-else>
      <div class="role-header">
        <h2>
          共 <strong>{{ roles.length }}</strong> 个角色
        </h2>
        <el-button type="primary" :icon="Plus" @click="openAddRole">新增角色</el-button>
      </div>

      <div v-loading="rolesLoading" class="roles-grid">
        <div v-if="!rolesLoading && roles.length === 0" class="roles-empty">
          <el-empty description="暂无角色数据，点击右上角新增角色" />
        </div>

        <div v-for="role in roles" :key="role.id" class="role-card">
          <div class="role-card-header">
            <div>
              <div class="role-name">{{ role.name }}</div>
              <div class="role-code">{{ role.code }}</div>
            </div>
            <div class="role-user-count">
              <strong>{{ role.userCount }}</strong> 用户
            </div>
          </div>

          <div class="role-desc">{{ role.description || '暂无描述' }}</div>

          <!-- 权限明细不在卡片展示：点「编辑权限」在弹窗的权限树中查看/配置（避免列表页加载权限树数据） -->

          <div class="role-actions">
            <el-tooltip
              content="超管角色拥有全部权限，无需配置"
              :disabled="!role.isSuperAdmin"
              placement="top"
            >
              <span>
                <el-button
                  size="small"
                  :icon="Setting"
                  :disabled="role.isSuperAdmin"
                  @click="openPermDialog(role)"
                >
                  编辑权限
                </el-button>
              </span>
            </el-tooltip>
            <el-tooltip
              v-if="!role.isSuperAdmin"
              :content="`该角色下有 ${role.userCount} 个用户，无法删除`"
              :disabled="role.userCount === 0"
              placement="top"
            >
              <span>
                <el-button
                  size="small"
                  type="danger"
                  plain
                  :icon="Delete"
                  :disabled="role.userCount > 0"
                  @click="handleDeleteRole(role)"
                >
                  删除
                </el-button>
              </span>
            </el-tooltip>
          </div>
        </div>
      </div>

      <!-- 新增角色 -->
      <el-dialog
        v-model="roleDialogVisible"
        title="新增角色"
        width="480px"
        destroy-on-close
        @closed="roleFormRef?.clearValidate()"
      >
        <el-form ref="roleFormRef" :model="roleForm" :rules="roleFormRules" label-width="90px">
          <el-form-item label="角色名称" prop="name">
            <el-input v-model="roleForm.name" placeholder="请输入角色名称" maxlength="30" />
          </el-form-item>
          <el-form-item label="角色编码" prop="code">
            <el-input v-model="roleForm.code" placeholder="如：content_editor" maxlength="30" />
          </el-form-item>
          <el-form-item label="角色描述" prop="description">
            <el-input
              v-model="roleForm.description"
              type="textarea"
              :rows="3"
              placeholder="请输入角色描述（选填）"
              maxlength="200"
              show-word-limit
            />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="roleDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="roleSubmitting" @click="submitRoleForm">
            确定
          </el-button>
        </template>
      </el-dialog>

      <!-- 权限配置 -->
      <el-dialog
        v-model="permDialogVisible"
        :title="permEditingRole ? `编辑权限 - ${permEditingRole.name}` : '编辑权限'"
        width="520px"
        destroy-on-close
      >
        <div v-if="permEditingRole" class="perm-edit-info">
          正在编辑：<strong>{{ permEditingRole.name }}</strong>（{{ permEditingRole.code }}）
        </div>
        <div v-loading="permLoading" class="perm-tree-wrap">
          <el-tree
            ref="permTreeRef"
            :data="permTreeData"
            :props="treeNodeProps"
            node-key="id"
            show-checkbox
            default-expand-all
            :expand-on-click-node="false"
          />
        </div>
        <template #footer>
          <el-button @click="permDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="permSaving" @click="saveRolePermissions">
            保存权限
          </el-button>
        </template>
      </el-dialog>
    </template>
  </div>
</template>

<style scoped>
.role-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.role-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.role-header h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 500;
  color: var(--text-secondary);
}

.role-header h2 strong {
  font-size: 20px;
  color: var(--text-primary);
}

.roles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
  min-height: 240px;
}

.roles-empty {
  grid-column: 1 / -1;
}

.role-card {
  display: flex;
  flex-direction: column;
  padding: 20px;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  /* 仅阴影过渡：实测本机 GPU 上 transform 过渡会使渲染冻结 ~11s/次（驱动级问题） */
  transition: box-shadow 0.2s;
}

.role-card:hover {
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
}

.role-card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.role-name {
  font-size: 17px;
  font-weight: 600;
  color: var(--text-primary);
}

.role-code {
  display: inline-block;
  margin-top: 6px;
  padding: 2px 8px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 12px;
  color: var(--text-secondary);
  font-family: 'Courier New', monospace;
}

.role-user-count {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.role-user-count strong {
  margin-right: 4px;
  font-size: 22px;
  color: #409eff;
}

.role-desc {
  flex: 1;
  min-height: 40px;
  margin: 12px 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-secondary);
}

.role-actions {
  display: flex;
  gap: 8px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #e4e7ed;
}

.perm-edit-info {
  margin-bottom: 12px;
  padding-bottom: 10px;
  font-size: 14px;
  color: var(--text-secondary);
  border-bottom: 1px solid #e4e7ed;
}

.perm-tree-wrap {
  min-height: 320px;
  max-height: 440px;
  overflow: auto;
}
</style>
