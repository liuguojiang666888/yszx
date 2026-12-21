<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <h2>登录</h2>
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
      <p>页面骨架，待接入接口</p>
      <div class="auth-links">
        <router-link to="/register">注册账号</router-link>
        <router-link to="/reset-password">找回密码</router-link>
      </div>
    </el-card>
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
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: var(--bg-color, #f5f7fa);
}

.auth-card {
  width: 400px;
  padding: 8px 16px 16px;
  border-radius: var(--border-radius, 8px);
}

.submit-btn {
  width: 100%;
}

.auth-links {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
}

.auth-links a {
  color: var(--primary-color, #2f54eb);
  text-decoration: none;
}
</style>
