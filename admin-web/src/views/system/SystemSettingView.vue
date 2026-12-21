<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules, UploadRequestOptions } from 'element-plus'
import { Check, Close, Picture, RefreshLeft, Upload } from '@element-plus/icons-vue'
import { fetchSettings, resetSettings, updateSettings, type SystemSettings } from '@/api/setting'
import { uploadImage } from '@/api/files'
import { useUserStore } from '@/store/user'
import { useSettingStore } from '@/store/setting'

const userStore = useUserStore()
const settingStore = useSettingStore()

// GET 登录即可；保存/重置需 system:setting（与 v-permission 判定一致：超管直通）
const canSave = computed(
  () =>
    userStore.adminInfo?.roleCode === 'super_admin' ||
    userStore.permissionCodes.includes('system:setting'),
)

const loading = ref(false)
const saving = ref(false)
const resetting = ref(false)
const logoUploading = ref(false)
const avatarUploading = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SystemSettings>({
  siteName: '',
  siteDescription: null,
  logoUrl: null,
  defaultAvatar: null,
})

const rules: FormRules = {
  siteName: [{ required: true, message: '请输入平台名称', trigger: 'blur' }],
}

/** 用接口返回的最新配置回填表单（A-T02/A-T03 均返回保存后的配置） */
function applySettings(settings: SystemSettings) {
  form.siteName = settings.siteName
  form.siteDescription = settings.siteDescription
  form.logoUrl = settings.logoUrl
  form.defaultAvatar = settings.defaultAvatar
}

async function loadSettings() {
  loading.value = true
  try {
    const settings = await fetchSettings()
    applySettings(settings)
  } catch {
    // 错误提示由 http 拦截器统一弹出，表单保持空态
  } finally {
    loading.value = false
  }
}

/** 上传前校验：仅 JPG/PNG 且 ≤5MB（与 A-F01 服务端校验口径一致） */
function beforeImageUpload(file: File): boolean {
  const allowedTypes = ['image/png', 'image/jpeg']
  if (!allowedTypes.includes(file.type)) {
    ElMessage.error('仅支持 JPG、PNG 格式图片')
    return false
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('图片大小不能超过 5MB')
    return false
  }
  return true
}

/** 自定义上传：调 A-F01 拿直链后回填表单字段 */
function createUploadRequest(
  field: 'logoUrl' | 'defaultAvatar',
  uploading: { value: boolean },
) {
  return async (options: UploadRequestOptions) => {
    uploading.value = true
    try {
      const { url } = await uploadImage(options.file)
      form[field] = url
      ElMessage.success('上传成功')
    } catch {
      // 类型/大小等业务错误已由 http 拦截器提示
    } finally {
      uploading.value = false
    }
  }
}

const logoRequest = createUploadRequest('logoUrl', logoUploading)
const avatarRequest = createUploadRequest('defaultAvatar', avatarUploading)

function clearLogo() {
  form.logoUrl = null
}

function clearAvatar() {
  form.defaultAvatar = null
}

/** 提交前把空串归一为 NULL（清空语义，后端亦按此存） */
function normalizePayload(): SystemSettings {
  return {
    siteName: form.siteName.trim(),
    siteDescription: form.siteDescription?.trim() || null,
    logoUrl: form.logoUrl || null,
    defaultAvatar: form.defaultAvatar || null,
  }
}

async function handleSave() {
  if (!canSave.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const latest = await updateSettings(normalizePayload())
    applySettings(latest)
    settingStore.apply(latest) // 同步侧边栏/顶栏品牌区与浏览器标题
    ElMessage.success('系统设置已保存')
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    saving.value = false
  }
}

async function handleReset() {
  if (!canSave.value) return
  try {
    await ElMessageBox.confirm(
      '确定恢复为系统默认设置吗？（平台名称恢复为「云枢智学」，描述、Logo、默认头像将被清空）',
      '恢复默认设置',
      { type: 'warning', confirmButtonText: '恢复默认', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  resetting.value = true
  try {
    const latest = await resetSettings()
    applySettings(latest)
    settingStore.apply(latest) // 同步侧边栏/顶栏品牌区与浏览器标题
    ElMessage.success('已恢复为默认设置')
  } catch {
    // 错误提示由 http 拦截器统一弹出
  } finally {
    resetting.value = false
  }
}

onMounted(loadSettings)
</script>

<template>
  <div class="setting-page">
    <el-alert
      class="setting-tip"
      type="info"
      :closable="false"
      show-icon
      title="以下设置同时作用于学员端展示：平台名称、平台描述、Logo 与默认头像"
      description="学员端页面的浏览器标题、品牌区与未设置头像的用户都会读取这里的配置。"
    />

    <el-card class="page-card" shadow="never" v-loading="loading">
      <template #header>
        <div class="card-header">
          <div>
            <span class="panel-title">基本信息设置</span>
            <span class="panel-desc">配置平台的基本信息与展示内容</span>
          </div>
        </div>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        :disabled="!canSave"
        label-width="140px"
        class="setting-form"
      >
        <el-form-item label="平台名称" prop="siteName">
          <el-input
            v-model="form.siteName"
            class="form-control"
            maxlength="50"
            show-word-limit
            placeholder="请输入平台名称"
          />
          <div class="form-hint">显示在浏览器标题和页面 Logo 旁的名称</div>
        </el-form-item>

        <el-form-item label="平台描述" prop="siteDescription">
          <el-input
            v-model="form.siteDescription"
            class="form-control form-textarea"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="请输入平台描述"
          />
        </el-form-item>

        <el-form-item label="平台 Logo">
          <div class="upload-group">
            <div class="file-preview">
              <img v-if="form.logoUrl" :src="form.logoUrl" alt="平台Logo" />
              <el-icon v-else :size="28"><Picture /></el-icon>
            </div>
            <div class="upload-side">
              <el-upload
                accept="image/png,image/jpeg"
                :show-file-list="false"
                :before-upload="beforeImageUpload"
                :http-request="logoRequest"
                :disabled="logoUploading"
              >
                <el-button :icon="Upload" :loading="logoUploading">选择图片</el-button>
              </el-upload>
              <el-button
                v-if="form.logoUrl"
                :icon="Close"
                :disabled="logoUploading"
                @click="clearLogo"
              >
                清空
              </el-button>
              <div class="form-hint">
                建议尺寸 256×256px，支持 JPG/PNG，≤5MB；{{ form.logoUrl ? '' : '未设置，前端将隐藏 Logo' }}
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="默认头像">
          <div class="upload-group">
            <div class="file-preview file-preview--avatar">
              <img v-if="form.defaultAvatar" :src="form.defaultAvatar" alt="默认头像" />
              <el-icon v-else :size="28"><Picture /></el-icon>
            </div>
            <div class="upload-side">
              <el-upload
                accept="image/png,image/jpeg"
                :show-file-list="false"
                :before-upload="beforeImageUpload"
                :http-request="avatarRequest"
                :disabled="avatarUploading"
              >
                <el-button :icon="Upload" :loading="avatarUploading">选择图片</el-button>
              </el-upload>
              <el-button
                v-if="form.defaultAvatar"
                :icon="Close"
                :disabled="avatarUploading"
                @click="clearAvatar"
              >
                清空
              </el-button>
              <div class="form-hint">
                用户未设置头像时显示，支持 JPG/PNG，≤5MB；{{ form.defaultAvatar ? '' : '未设置，使用默认头像' }}
              </div>
            </div>
          </div>
        </el-form-item>
      </el-form>

      <div class="form-footer">
        <el-button
          v-permission="'system:setting'"
          :icon="RefreshLeft"
          :loading="resetting"
          :disabled="!canSave"
          @click="handleReset"
        >
          恢复默认
        </el-button>
        <el-button
          v-permission="'system:setting'"
          type="primary"
          :icon="Check"
          :loading="saving"
          :disabled="!canSave"
          @click="handleSave"
        >
          保存修改
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.setting-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.setting-tip {
  border-radius: 8px;
}

.page-card {
  min-height: 320px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.panel-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
  margin-right: 12px;
}

.panel-desc {
  font-size: 13px;
  color: var(--text-secondary);
}

.setting-form {
  max-width: 720px;
}

.form-control {
  width: 100%;
  max-width: 400px;
}

.form-textarea {
  max-width: 500px;
}

.form-hint {
  width: 100%;
  font-size: 12px;
  line-height: 1.5;
  color: var(--text-secondary);
  margin-top: 6px;
}

.upload-group {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  width: 100%;
}

.file-preview {
  width: 80px;
  height: 80px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border-light, #dcdfe6);
  border-radius: 8px;
  background: var(--bg-page, #f5f7fa);
  overflow: hidden;
  color: var(--text-secondary);
}

.file-preview--avatar {
  border-radius: 50%;
}

.file-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.upload-side {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  max-width: 440px;
}

.form-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--border-light, #e4e7ed);
  margin-top: 8px;
}
</style>
