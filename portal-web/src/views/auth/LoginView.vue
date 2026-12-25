<template>
  <div class="auth-page">
    <!-- 封面左栏：刊名区 -->
    <section class="cover-panel">
      <div class="cover-top">
        <span class="cover-kicker">学员专刊 · READER ACCESS</span>
        <h1 class="cover-title">
          云枢<br />智学
        </h1>
        <p class="cover-sub">YUNSHU REVIEW — 学习 · 刷题 · 面试</p>
      </div>
      <div class="cover-bottom">
        <span class="cover-issue">VOL.01</span>
        <span class="cover-tagline">「 每一次翻页，都离上岸更近一步 」</span>
      </div>
    </section>

    <!-- 封面右栏：登录表单 -->
    <section class="form-panel">
      <div class="form-frame">
        <span class="kicker">Sign in · 登录</span>
        <h2 class="form-title">读者登录</h2>
        <hr class="editorial-rule" />

        <el-form :model="form" label-position="top" @submit.prevent>
          <el-form-item label="手机号">
            <el-input v-model="form.phone" placeholder="请输入手机号" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              show-password
              autocomplete="current-password"
            />
          </el-form-item>
          <el-button type="primary" class="submit-btn" @click="onSubmit">登录</el-button>
        </el-form>
        <p class="skeleton-note">页面骨架，待接入接口</p>
        <div class="auth-links">
          <router-link to="/register">注册账号</router-link>
          <router-link to="/reset-password">找回密码</router-link>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { reactive } from 'vue'

const form = reactive({
  phone: '',
  password: '',
})

// TODO: 提交登录 —— 调用 auth 登录接口（P-A01），成功后 user store setToken 并跳转 redirect
function onSubmit() {
  // TODO: 待接口接入
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(320px, 5fr) minmax(420px, 7fr);
  background-color: var(--paper);
}

/* —— 左：封面刊名 —— */
.cover-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 56px 48px;
  background: var(--ink);
  color: var(--paper);
  overflow: hidden;
}

/* 封面巨型页码装饰 */
.cover-panel::after {
  content: '01';
  position: absolute;
  right: -18px;
  bottom: -58px;
  font-family: var(--font-accent);
  font-style: italic;
  font-weight: 700;
  font-size: 240px;
  line-height: 1;
  color: rgba(247, 243, 236, 0.06);
  pointer-events: none;
}

.cover-kicker {
  display: inline-block;
  font-size: 12px;
  letter-spacing: 0.34em;
  text-transform: uppercase;
  color: var(--vermilion);
}

.cover-title {
  margin: 26px 0 18px;
  font-family: var(--font-display);
  font-weight: 900;
  font-size: clamp(64px, 8vw, 104px);
  line-height: 1.04;
  letter-spacing: 0.08em;
  color: var(--paper);
}

.cover-sub {
  margin: 0;
  font-family: var(--font-accent);
  font-style: italic;
  font-size: 15px;
  letter-spacing: 0.18em;
  color: rgba(247, 243, 236, 0.72);
}

.cover-bottom {
  display: flex;
  flex-direction: column;
  gap: 10px;
  border-top: 1px solid rgba(247, 243, 236, 0.28);
  padding-top: 18px;
}

.cover-issue {
  font-family: var(--font-accent);
  font-weight: 700;
  font-size: 13px;
  letter-spacing: 0.3em;
  color: var(--vermilion);
}

.cover-tagline {
  font-family: var(--font-display);
  font-size: 15px;
  letter-spacing: 0.12em;
  color: rgba(247, 243, 236, 0.85);
}

/* —— 右：表单 —— */
.form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px 32px;
  background:
    linear-gradient(rgba(28, 26, 22, 0.03) 1px, transparent 1px) 0 0 / 100% 32px,
    var(--paper);
}

.form-frame {
  width: 100%;
  max-width: 400px;
  padding: 36px 36px 30px;
  background: var(--paper-card);
  border: 1px solid var(--hairline);
  border-top: 3px solid var(--ink);
  box-shadow: 6px 6px 0 rgba(28, 26, 22, 0.06);
  animation: cover-rise 0.6s cubic-bezier(0.22, 0.61, 0.36, 1) both;
}

.form-title {
  margin: 12px 0 0;
  font-family: var(--font-display);
  font-weight: 900;
  font-size: 34px;
  letter-spacing: 0.06em;
  color: var(--ink);
}

.form-frame :deep(.editorial-rule) {
  margin: 16px 0 24px;
}

.form-frame :deep(.el-form-item__label) {
  font-family: var(--font-display);
  font-weight: 700;
  font-size: 14px;
  letter-spacing: 0.1em;
  color: var(--ink);
  margin-bottom: 4px;
}

.form-frame :deep(.el-input__wrapper) {
  padding: 4px 12px;
  box-shadow: 0 0 0 1px var(--hairline) inset;
  background: var(--paper-card);
}

.form-frame :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1.5px var(--ink) inset;
}

.submit-btn {
  width: 100%;
  margin-top: 6px;
  height: 42px;
  font-weight: 700;
  letter-spacing: 0.3em;
  text-indent: 0.3em;
}

.skeleton-note {
  display: inline-block;
  margin: 16px 0 0;
  padding: 4px 12px;
  font-size: 12px;
  letter-spacing: 0.1em;
  color: var(--ink-soft);
  background: var(--paper-deep);
  border-left: 3px solid var(--vermilion);
}

.auth-links {
  display: flex;
  justify-content: space-between;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--hairline);
  font-size: 14px;
  letter-spacing: 0.08em;
}

.auth-links a {
  color: var(--vermilion);
  text-decoration: none;
  border-bottom: 1px solid transparent;
  transition: border-color 0.2s;
}

.auth-links a:hover {
  border-bottom-color: var(--vermilion);
}

@keyframes cover-rise {
  from {
    opacity: 0;
    transform: translateY(18px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 860px) {
  .auth-page {
    grid-template-columns: 1fr;
  }

  .cover-panel {
    padding: 36px 28px 30px;
    gap: 26px;
  }

  .cover-title {
    font-size: clamp(52px, 14vw, 72px);
  }

  .cover-panel::after {
    font-size: 150px;
    bottom: -34px;
  }
}
</style>
