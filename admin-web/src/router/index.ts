import { createRouter, createWebHistory } from 'vue-router'
import { REQUIRE_LOGIN } from '@/constants/app'
import { useUserStore } from '@/store/user'

// 管理端 token（与学员端隔离）
const TOKEN_KEY = 'admin_access_token'

const router = createRouter({
  // 与部署路径一致（D20：/admin/）
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      // 登录路由：全公开
      path: '/login',
      name: 'login',
      component: () => import('@/views/login/LoginView.vue'),
      meta: { requiresAuth: false, title: '登录' },
    },
    {
      path: '/',
      component: () => import('@/layouts/AdminLayout.vue'),
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/dashboard/DashboardView.vue'),
          meta: { requiresAuth: true, title: '数据看板' },
        },
        // —— 内容管理 ——
        {
          path: 'content/subject',
          name: 'content-subject',
          component: () => import('@/views/content/SubjectView.vue'),
          meta: { requiresAuth: true, title: '学科管理' },
        },
        {
          path: 'content/course',
          name: 'content-course',
          component: () => import('@/views/content/CourseView.vue'),
          meta: { requiresAuth: true, title: 'B站课程库' },
        },
        {
          path: 'content/question',
          name: 'content-question',
          component: () => import('@/views/content/QuestionView.vue'),
          meta: { requiresAuth: true, title: '题库管理' },
        },
        {
          path: 'content/interview-bank',
          name: 'content-interview-bank',
          component: () => import('@/views/content/InterviewBankView.vue'),
          meta: { requiresAuth: true, title: '面试题库' },
        },
        {
          path: 'content/route',
          name: 'content-route',
          component: () => import('@/views/content/RouteView.vue'),
          meta: { requiresAuth: true, title: '学习路线' },
        },
        // —— 学员管理 ——
        {
          path: 'student',
          name: 'student-list',
          component: () => import('@/views/student/StudentListView.vue'),
          meta: { requiresAuth: true, title: '学员管理' },
        },
        {
          path: 'student/:id',
          name: 'student-detail',
          component: () => import('@/views/student/StudentDetailView.vue'),
          meta: { requiresAuth: true, title: '学员详情' },
        },
        // —— 系统管理 ——
        {
          path: 'system/user',
          name: 'system-user',
          component: () => import('@/views/system/UserView.vue'),
          meta: { requiresAuth: true, title: '用户管理' },
        },
        {
          path: 'system/role',
          name: 'system-role',
          component: () => import('@/views/system/RoleView.vue'),
          meta: { requiresAuth: true, title: '角色管理' },
        },
        {
          path: 'system/log',
          name: 'system-log',
          component: () => import('@/views/system/OperationLogView.vue'),
          meta: { requiresAuth: true, title: '操作日志' },
        },
        {
          path: 'system/setting',
          name: 'system-setting',
          component: () => import('@/views/system/SystemSettingView.vue'),
          meta: { requiresAuth: true, title: '系统设置' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard',
    },
  ],
})

// 登录守卫：按 localStorage token 判定（REQUIRE_LOGIN 为 false 时跳过，便于免登录预览）
router.beforeEach(async (to) => {
  if (!REQUIRE_LOGIN) {
    return true
  }

  const token = localStorage.getItem(TOKEN_KEY)

  if (to.meta.requiresAuth && !token) {
    return { path: '/login', query: to.fullPath ? { redirect: to.fullPath } : undefined }
  }

  // 已登录访问登录页 → 回首页（避免停留在登录页）
  if (to.path === '/login' && token) {
    return { path: '/dashboard' }
  }

  // 已登录进入业务页：装载 A-A04 权限上下文（菜单/按钮依赖）；失败清态回登录页
  const needsProfile = token && to.matched.some((record) => record.meta.requiresAuth)
  if (needsProfile) {
    const userStore = useUserStore()
    if (!userStore.profileLoaded) {
      try {
        await userStore.loadProfile()
      } catch {
        userStore.forceClear()
        return { path: '/login', query: to.fullPath ? { redirect: to.fullPath } : undefined }
      }
    }
  }

  return true
})

export default router
