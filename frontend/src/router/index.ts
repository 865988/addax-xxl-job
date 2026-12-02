import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import AppLayout from '@/layout/AppLayout.vue'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: AppLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '总览仪表盘' }
      },
      {
        path: 'projects',
        name: 'Projects',
        component: () => import('@/views/ProjectView.vue'),
        meta: { title: '项目管理' }
      },
      {
        path: 'datasources',
        name: 'Datasources',
        component: () => import('@/views/DatasourceView.vue'),
        meta: { title: '数据源管理' }
      },
      {
        path: 'templates',
        name: 'Templates',
        component: () => import('@/views/TemplateView.vue'),
        meta: { title: '任务模板' }
      },
      {
        path: 'jobs',
        name: 'Jobs',
        component: () => import('@/views/JobInfoView.vue'),
        meta: { title: 'Job JSON 管理' }
      },
      {
        path: 'build/single',
        name: 'SingleBuild',
        component: () => import('@/views/SingleBuildView.vue'),
        meta: { title: '单个构建' }
      },
      {
        path: 'build/batch',
        name: 'BatchBuild',
        component: () => import('@/views/BatchBuildView.vue'),
        meta: { title: '批量构建' }
      },
      {
        path: 'logs',
        name: 'Logs',
        component: () => import('@/views/ExecutionLogView.vue'),
        meta: { title: '执行日志管理' }
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('@/views/UserView.vue'),
        meta: { title: '用户管理', requiresAdmin: true }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, _from, next) => {
  const auth = useAuthStore()
  if (to.path === '/login') {
    return auth.isLoggedIn ? next('/dashboard') : next()
  }
  if (!auth.isLoggedIn) {
    return next('/login')
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return next('/dashboard')
  }
  next()
})

export default router
