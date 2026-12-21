import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { getToken } from '@/utils/token'

/**
 * 路由分区：
 * - 公开区：/ 首页、/questions 题库中心、/login、/register、/reset-password（不挂 MainLayout）
 * - 登录区：meta.requiresAuth，挂 MainLayout，全局守卫按 localStorage token 判定
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    children: [
      { path: '', name: 'home', component: () => import('@/views/home/HomeView.vue') },
      {
        path: 'questions',
        name: 'questions',
        component: () => import('@/views/questions/QuestionBankView.vue'),
      },
      {
        path: 'practice',
        name: 'practice',
        component: () => import('@/views/practice/PracticeView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'wrong-book',
        name: 'wrong-book',
        component: () => import('@/views/wrong-book/WrongBookView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'routes',
        name: 'routes',
        component: () => import('@/views/routes/RouteView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'interview',
        name: 'interview',
        component: () => import('@/views/interview/InterviewSetupView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'interview/ongoing',
        name: 'interview-ongoing',
        component: () => import('@/views/interview/InterviewOngoingView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'interview/report/:id',
        name: 'interview-report',
        component: () => import('@/views/interview/InterviewReportView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'interview/records',
        name: 'interview-records',
        component: () => import('@/views/interview/InterviewRecordsView.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/profile/ProfileView.vue'),
        meta: { requiresAuth: true },
      },
    ],
  },
  { path: '/login', name: 'login', component: () => import('@/views/auth/LoginView.vue') },
  { path: '/register', name: 'register', component: () => import('@/views/auth/RegisterView.vue') },
  {
    path: '/reset-password',
    name: 'reset-password',
    component: () => import('@/views/auth/ResetPasswordView.vue'),
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

// 全局守卫：登录区按 localStorage token 判定，未登录跳 /login 并带 redirect 参数
router.beforeEach((to) => {
  if (to.meta.requiresAuth && !getToken()) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
