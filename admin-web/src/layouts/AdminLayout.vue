<script setup lang="ts">
import { computed, onMounted } from 'vue'
import type { Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  ChatLineSquare,
  Collection,
  Document,
  FolderOpened,
  Guide,
  Key,
  Odometer,
  Setting,
  Tickets,
  Tools,
  User,
  UserFilled,
  VideoCamera,
} from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { useSettingStore } from '@/store/setting'
import SiteLogo from '@/components/SiteLogo.vue'
import { REQUIRE_LOGIN } from '@/constants/app'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const settingStore = useSettingStore()

/** 当前管理员（A-A04 回填；未装载时显示「管理员」兜底） */
const adminName = computed(() => userStore.adminInfo?.account || '管理员')

/** 头像首字母（截图样式：圆形字母头像） */
const userInitial = computed(() => adminName.value.trim().charAt(0).toUpperCase() || '管')

/** 品牌区与顶栏标题读取系统设置（A-T01；未加载时回退默认名） */
const siteName = computed(() => settingStore.siteName)

onMounted(() => {
  // 设置由系统设置页保存后经 store.apply 即时刷新，此处仅首次进入时拉取
  settingStore.load()
})

/** 菜单项：与页面清单一一对应 */
interface MenuItem {
  path: string
  title: string
  /** 左侧图标 */
  icon: Component
  /** 权限码（04 附录 A）；空字符串 = 无权限要求 */
  permission?: string
  /** 仅超级管理员可见（角色管理不设权限码，按 roleCode 判定，D4-5） */
  superAdminOnly?: boolean
}

/** 顶级菜单（无分组） */
const topMenus: MenuItem[] = [
  { path: '/dashboard', title: '数据看板', icon: Odometer, permission: 'dashboard:view' },
]

/** 分组菜单 */
const groups: { index: string; title: string; icon: Component; items: MenuItem[] }[] = [
  {
    index: 'content',
    title: '内容管理',
    icon: FolderOpened,
    items: [
      { path: '/content/subject', title: '学科管理', icon: Collection, permission: 'subject:view' },
      { path: '/content/course', title: 'B站课程库', icon: VideoCamera, permission: 'course:view' },
      { path: '/content/question', title: '题库管理', icon: Document, permission: 'question:view' },
      { path: '/content/interview-bank', title: '面试题库', icon: ChatLineSquare, permission: 'interviewbank:view' },
      { path: '/content/route', title: '学习路线', icon: Guide, permission: 'route:view' },
    ],
  },
  {
    index: 'student',
    title: '学员管理',
    icon: UserFilled,
    items: [
      { path: '/student', title: '学员列表', icon: User, permission: 'student:view' },
    ],
  },
  {
    index: 'system',
    title: '系统管理',
    icon: Setting,
    items: [
      { path: '/system/user', title: '用户管理', icon: User, permission: 'user:view' },
      { path: '/system/role', title: '角色管理', icon: Key, superAdminOnly: true },
      { path: '/system/log', title: '操作日志', icon: Tickets, permission: 'system:log_view' },
      { path: '/system/setting', title: '系统设置', icon: Tools, permission: 'system:setting' },
    ],
  },
]

/** 菜单可见性（A-A04 权限上下文）：超管 profile 返回全部权限码；免登录预览时全量展示 */
function isVisible(item: MenuItem): boolean {
  if (!REQUIRE_LOGIN) return true
  if (item.superAdminOnly) return userStore.adminInfo?.roleCode === 'super_admin'
  if (!item.permission) return true
  return userStore.permissionCodes.includes(item.permission)
}

const visibleTopMenus = computed(() => topMenus.filter(isVisible))

/** 分组菜单：组内无可见项时整组隐藏 */
const visibleGroups = computed(() =>
  groups
    .map((group) => ({ ...group, items: group.items.filter(isVisible) }))
    .filter((group) => group.items.length > 0),
)

const activeMenu = computed(() => route.path)

/** 退出登录（A-A03：服务端拉黑令牌，失败也清本地保证可退出） */
async function onLogout() {
  await userStore.logout()
  router.push('/login')
}

/** 用户下拉菜单命令分发 */
function onUserCommand(command: string | number | object) {
  if (command === 'logout') onLogout()
}
</script>

<template>
  <el-container class="admin-layout">
    <el-aside width="var(--admin-sidebar-width)" class="admin-aside">
      <div class="admin-logo">
        <SiteLogo :size="22" />
        <span>{{ siteName }}</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :router="true"
        background-color="var(--sidebar-bg)"
        text-color="var(--sidebar-text)"
        active-text-color="#ffffff"
        class="admin-menu"
      >
        <el-menu-item v-for="item in visibleTopMenus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.title }}</span>
        </el-menu-item>

        <el-sub-menu v-for="group in visibleGroups" :key="group.index" :index="group.index">
          <template #title>
            <el-icon><component :is="group.icon" /></el-icon>
            <span>{{ group.title }}</span>
          </template>
          <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="admin-header" height="var(--admin-header-height)">
        <span class="admin-title">
          <SiteLogo :size="18" />
          <span>{{ siteName }}管理后台</span>
        </span>
        <div class="admin-user">
          <el-dropdown trigger="click" @command="onUserCommand">
            <span class="admin-user-trigger">
              <span class="admin-user-avatar">{{ userInitial }}</span>
              <span class="admin-user-name">{{ adminName }}</span>
              <el-icon class="admin-user-arrow"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin-layout {
  min-height: 100vh;
}

.admin-aside {
  background: var(--sidebar-bg);
  overflow: auto;
}

.admin-logo {
  height: var(--admin-header-height);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #ffffff;
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 1px;
}

.admin-menu {
  border-right: none;
}

.admin-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #ffffff;
  border-bottom: 1px solid #e4e7ed;
}

.admin-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary, #303133);
}

.admin-user {
  display: flex;
  align-items: center;
}

.admin-user :deep(.el-dropdown),
.admin-user :deep(.el-dropdown:focus),
.admin-user :deep(.el-dropdown:focus-visible) {
  outline: none;
}

/* 截图样式：胶囊容器包裹头像 + 用户名 + 箭头（无描边，悬停浅灰底） */
.admin-user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 12px;
  border: none;
  outline: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  transition: background-color 0.2s;
}

.admin-user-trigger:hover {
  background: #f5f7fa;
}

.admin-user-trigger:focus,
.admin-user-trigger:focus-visible {
  outline: none;
}

.admin-user-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #7c6cf5;
  color: #ffffff;
  font-size: 14px;
  font-weight: 600;
}

.admin-user-name {
  color: var(--text-primary, #303133);
  font-size: 14px;
}

.admin-user-arrow {
  color: #909399;
  font-size: 12px;
}

.admin-main {
  background: var(--bg-page);
}
</style>
