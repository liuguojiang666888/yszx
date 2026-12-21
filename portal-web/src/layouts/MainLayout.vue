<template>
  <div class="main-layout">
    <header class="layout-header">
      <div class="header-left">
        <router-link to="/" class="logo">云枢智学</router-link>
        <el-menu
          mode="horizontal"
          :ellipsis="false"
          router
          :default-active="activeMenu"
          class="nav-menu"
          :border-bottom="false"
        >
          <el-menu-item index="/">首页</el-menu-item>
          <el-menu-item index="/questions">题库中心</el-menu-item>
          <el-menu-item index="/practice">刷题</el-menu-item>
          <el-menu-item index="/wrong-book">错题本</el-menu-item>
          <el-menu-item index="/routes">学习路线</el-menu-item>
          <el-menu-item index="/interview">AI面试</el-menu-item>
          <el-menu-item index="/profile">个人中心</el-menu-item>
        </el-menu>
      </div>
      <div class="header-right">
        <!-- 登录态占位：接入 P-A01 后替换为用户下拉菜单 -->
        <router-link v-if="!userStore.token" to="/login" class="login-link">
          登录
        </router-link>
        <span v-else class="user-placeholder">已登录（占位）</span>
      </div>
    </header>

    <main class="layout-main">
      <router-view />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const userStore = useUserStore()

// AI 面试子页面高亮父级菜单
const activeMenu = computed(() => {
  if (route.path.startsWith('/interview')) return '/interview'
  return route.path
})
</script>

<style scoped>
.main-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.layout-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  background-color: #fff;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);
}

.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.logo {
  font-size: 18px;
  font-weight: 700;
  color: var(--primary-color, #2f54eb);
  text-decoration: none;
  white-space: nowrap;
}

.nav-menu {
  border-bottom: none !important;
}

.login-link {
  color: var(--primary-color, #2f54eb);
  text-decoration: none;
  font-size: 14px;
}

.user-placeholder {
  color: var(--text-color-secondary, #909399);
  font-size: 14px;
}

.layout-main {
  flex: 1;
  padding: 24px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}
</style>
