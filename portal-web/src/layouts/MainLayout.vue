<template>
  <div class="main-layout">
    <!-- 报头行：刊名 + 期号日期（装饰性展示，不参与业务） -->
    <div class="masthead">
      <div class="masthead-inner">
        <router-link to="/" class="masthead-name">
          云枢智学
          <span class="masthead-en">YUNSHU REVIEW</span>
        </router-link>
        <span class="masthead-issue">{{ todayLabel }}</span>
      </div>
    </div>

    <!-- 目录条：导航 + 登录入口 -->
    <header class="layout-header">
      <div class="header-left">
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
          登录 / LOGIN
        </router-link>
        <span v-else class="user-placeholder">已登录（占位）</span>
      </div>
    </header>

    <main class="layout-main">
      <router-view />
    </main>

    <!-- 报尾：刊名脚注 -->
    <footer class="colophon">
      <span class="colophon-rule"></span>
      <p>云枢智学 · 学员在线学习刊物 &nbsp;|&nbsp; YUNSHU REVIEW</p>
    </footer>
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

/** 报头日期（纯装饰展示） */
const todayLabel = computed(() => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `VOL.01 — ${now.getFullYear()}.${pad(now.getMonth() + 1)}.${pad(now.getDate())}`
})
</script>

<style scoped>
.main-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

/* —— 报头 —— */
.masthead {
  background: var(--ink);
  color: var(--paper);
}

.masthead-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 14px 24px 12px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
}

.masthead-name {
  font-family: var(--font-display);
  font-weight: 900;
  font-size: 26px;
  letter-spacing: 0.14em;
  color: var(--paper);
  text-decoration: none;
  display: inline-flex;
  align-items: baseline;
  gap: 14px;
}

.masthead-en {
  font-family: var(--font-accent);
  font-style: italic;
  font-weight: 700;
  font-size: 13px;
  letter-spacing: 0.22em;
  color: var(--vermilion);
}

.masthead-issue {
  font-family: var(--font-accent);
  font-size: 12px;
  letter-spacing: 0.18em;
  color: rgba(247, 243, 236, 0.66);
  white-space: nowrap;
}

/* —— 目录条 —— */
.layout-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 24px;
  background-color: var(--paper-card);
  border-bottom: 1px solid var(--ink);
  box-shadow: 0 3px 0 -1px var(--hairline);
}

.header-left {
  display: flex;
  align-items: center;
  min-width: 0;
}

/* 导航：去 EP 默认，改字距 + 朱红下划线指示 */
.nav-menu {
  border-bottom: none !important;
  background: transparent;
}

.nav-menu :deep(.el-menu-item) {
  font-family: var(--font-body);
  font-size: 14px;
  letter-spacing: 0.14em;
  color: var(--ink-soft);
  height: 46px;
  line-height: 46px;
  border-bottom: none !important;
}

.nav-menu :deep(.el-menu-item:hover) {
  color: var(--ink);
  background: transparent;
}

.nav-menu :deep(.el-menu-item.is-active) {
  color: var(--ink);
  font-weight: 700;
  background: transparent;
  border-bottom: none !important;
}

/* 激活态：底部朱红短棒（::after 挂在 item 内） */
.nav-menu :deep(.el-menu-item.is-active)::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: 6px;
  transform: translateX(-50%);
  width: 22px;
  height: 3px;
  background: var(--vermilion);
}

.header-right {
  flex-shrink: 0;
}

.login-link {
  font-family: var(--font-accent);
  font-style: italic;
  font-weight: 700;
  font-size: 14px;
  letter-spacing: 0.1em;
  color: var(--vermilion);
  text-decoration: none;
  border-bottom: 1px solid transparent;
  transition: border-color 0.2s;
}

.login-link:hover {
  border-bottom-color: var(--vermilion);
}

.user-placeholder {
  color: var(--ink-faint);
  font-size: 13px;
  letter-spacing: 0.08em;
}

/* —— 正文栏 —— */
.layout-main {
  flex: 1;
  padding: 36px 24px 56px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}

/* —— 报尾 —— */
.colophon {
  padding: 0 24px 30px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
  text-align: center;
}

.colophon-rule {
  display: block;
  border-top: 1px solid var(--ink);
  position: relative;
  margin-bottom: 14px;
}

.colophon-rule::after {
  content: '';
  position: absolute;
  left: 0;
  top: 3px;
  width: 100%;
  border-top: 1px solid var(--hairline);
}

.colophon p {
  margin: 0;
  font-family: var(--font-accent);
  font-style: italic;
  font-size: 12px;
  letter-spacing: 0.16em;
  color: var(--ink-faint);
}
</style>
