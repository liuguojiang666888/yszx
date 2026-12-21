<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { FolderOpened, Lock, Odometer, User, UserFilled } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { useSettingStore } from '@/store/setting'
import { fetchPublicSiteSettings } from '@/api/setting'
import SiteLogo from '@/components/SiteLogo.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const settingStore = useSettingStore()

/** 平台名称读取系统设置（P-S01 公开接口；未加载时回退默认名） */
const siteName = computed(() => settingStore.siteName)

// 登录页未登录：走学员端公开接口 P-S01 读配置（D4-23），失败静默降级为默认品牌名
onMounted(async () => {
  try {
    settingStore.apply(await fetchPublicSiteSettings())
  } catch {
    // 品牌区回退内置默认名，不打扰登录流程
  }
})

const formRef = ref<FormInstance>()
const submitting = ref(false)

// 后台登录（A-A01）：账号 = 用户名或手机号（Q4）
const form = reactive({
  account: '',
  password: '',
})

const rules: FormRules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度须为 6~20 位', trigger: 'blur' },
  ],
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await userStore.login({ account: form.account.trim(), password: form.password })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    router.replace(redirect)
  } catch {
    // 错误提示由 http 拦截器统一弹出（业务错误/401 等）
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <!-- 左侧品牌区：与管理端侧边栏同色系（D20 深色风格） -->
    <div class="login-brand">
      <div class="brand-decor brand-decor--one" />
      <div class="brand-decor brand-decor--two" />
      <div class="brand-content">
        <div class="brand-logo">
          <SiteLogo :size="36" />
        </div>
        <h1 class="brand-title">{{ siteName }}</h1>
        <p class="brand-subtitle">AI 学习平台 · 管理后台</p>
        <ul class="brand-features">
          <li><el-icon><FolderOpened /></el-icon>内容与题库一站式管理</li>
          <li><el-icon><UserFilled /></el-icon>学员全周期运营</li>
          <li><el-icon><Odometer /></el-icon>数据看板实时洞察</li>
        </ul>
      </div>
      <p class="brand-footer">© 2026 {{ siteName }} · Yunshu Zhixue</p>
    </div>

    <!-- 右侧登录表单 -->
    <div class="login-main">
      <div class="login-box">
        <h2 class="login-heading">欢迎登录</h2>
        <p class="login-tip">登录以继续管理{{ siteName }}平台</p>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          size="large"
          class="login-form"
          @submit.prevent="onSubmit"
        >
          <el-form-item prop="account">
            <el-input
              v-model="form.account"
              placeholder="用户名或手机号"
              :prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="密码"
              :prefix-icon="Lock"
              show-password
              autocomplete="current-password"
              @keyup.enter="onSubmit"
            />
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            native-type="submit"
            class="login-submit"
            :loading="submitting"
          >
            {{ submitting ? '登录中…' : '登 录' }}
          </el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  background: var(--bg-page);
}

/* —— 左侧品牌区 —— */
.login-brand {
  position: relative;
  flex: 0 0 44%;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px 56px;
  overflow: hidden;
  background: linear-gradient(160deg, #1f2937 0%, #111827 100%);
  color: #ffffff;
}

.brand-decor {
  position: absolute;
  border-radius: 50%;
  filter: blur(2px);
  opacity: 0.18;
  background: radial-gradient(circle, #409eff 0%, transparent 70%);
  pointer-events: none;
}

.brand-decor--one {
  width: 360px;
  height: 360px;
  top: -120px;
  right: -100px;
}

.brand-decor--two {
  width: 280px;
  height: 280px;
  bottom: -80px;
  left: -60px;
  background: radial-gradient(circle, #36cfc9 0%, transparent 70%);
}

.brand-content {
  position: relative;
  z-index: 1;
}

.brand-logo {
  width: 64px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 16px;
  background: linear-gradient(135deg, #409eff 0%, #36cfc9 100%);
  box-shadow: 0 8px 24px rgba(64, 158, 255, 0.35);
  margin-bottom: 24px;
}

.brand-title {
  margin: 0;
  font-size: 36px;
  font-weight: 700;
  letter-spacing: 4px;
}

.brand-subtitle {
  margin: 10px 0 0;
  font-size: 15px;
  color: #9ca3af;
  letter-spacing: 2px;
}

.brand-features {
  list-style: none;
  margin: 40px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
  color: #d1d5db;
  font-size: 14px;
}

.brand-features li {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-features .el-icon {
  color: #36cfc9;
}

.brand-footer {
  position: absolute;
  bottom: 24px;
  left: 0;
  right: 0;
  text-align: center;
  margin: 0;
  font-size: 12px;
  color: #6b7280;
}

/* —— 右侧表单区 —— */
.login-main {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}

.login-box {
  width: 100%;
  max-width: 400px;
}

.login-heading {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  color: var(--text-primary);
}

.login-tip {
  margin: 8px 0 32px;
  font-size: 14px;
  color: var(--text-secondary);
}

.login-form :deep(.el-input__wrapper) {
  padding: 4px 12px;
}

.login-submit {
  width: 100%;
  margin-top: 4px;
  font-size: 16px;
  letter-spacing: 4px;
}

/* 窄屏隐藏品牌区，表单居中 */
@media (max-width: 860px) {
  .login-brand {
    display: none;
  }
}
</style>
