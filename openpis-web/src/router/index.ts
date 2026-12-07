import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/login/index.vue'),
      meta: { title: '登录' }
    },
    {
      path: '/player',
      name: 'Player',
      component: () => import('@/views/player/index.vue'),
      meta: { standalone: true, title: 'Web 播放终端' }
    },
    {
      path: '/dashboard',
      component: () => import('@/views/dashboard/index.vue'),
      meta: { requiresAuth: true },
      redirect: '/dashboard/home',
      children: [
        {
          path: 'home',
          name: 'Home',
          component: () => import('@/views/dashboard/Home.vue'),
          meta: { title: 'OCC 态势总览', activeMenu: '/dashboard/home' }
        },
        {
          path: 'device',
          name: 'DeviceMonitor',
          component: () => import('@/views/device/index.vue'),
          meta: { title: '终端监控中心', activeMenu: '/dashboard/device' }
        },
        {
          path: 'material',
          name: 'Material',
          component: () => import('@/views/material/index.vue'),
          meta: { title: '媒体素材库', activeMenu: '/dashboard/material' }
        },
        {
          path: 'playlist',
          name: 'Playlist',
          component: () => import('@/views/playlist/index.vue'),
          meta: { title: '播表管理', activeMenu: '/dashboard/playlist' }
        },
        {
          path: 'playlist/create',
          name: 'PlaylistCreate',
          component: () => import('@/views/playlist/PlaylistForm.vue'),
          meta: { title: '新建播表', activeMenu: '/dashboard/playlist' }
        },
        {
          path: 'playlist/edit/:id',
          name: 'PlaylistEdit',
          component: () => import('@/views/playlist/PlaylistForm.vue'),
          meta: { title: '编辑播表', activeMenu: '/dashboard/playlist' }
        },
        {
          path: 'layout',
          name: 'Layout',
          component: () => import('@/views/layout/index.vue'),
          meta: { title: '版面布局', activeMenu: '/dashboard/layout' }
        },
        {
          path: 'layout/create',
          name: 'LayoutCreate',
          component: () => import('@/views/layout/LayoutEditor.vue'),
          meta: { title: '新建布局', activeMenu: '/dashboard/layout' }
        },
        {
          path: 'layout/edit/:id',
          name: 'LayoutEdit',
          component: () => import('@/views/layout/LayoutEditor.vue'),
          meta: { title: '编辑布局', activeMenu: '/dashboard/layout' }
        },
        {
          path: 'program',
          name: 'Program',
          component: () => import('@/views/program/index.vue'),
          meta: { title: '栏目管理', activeMenu: '/dashboard/program' }
        },
        {
          path: 'program/create',
          name: 'ProgramCreate',
          component: () => import('@/views/program/ProgramForm.vue'),
          meta: { title: '新建栏目', activeMenu: '/dashboard/program' }
        },
        {
          path: 'program/edit/:id',
          name: 'ProgramEdit',
          component: () => import('@/views/program/ProgramForm.vue'),
          meta: { title: '编辑栏目', activeMenu: '/dashboard/program' }
        },
        {
          path: 'plan',
          name: 'Plan',
          component: () => import('@/views/plan/index.vue'),
          meta: { title: '播控计划', activeMenu: '/dashboard/plan' }
        },
        {
          path: 'plan/create',
          name: 'PlanCreate',
          component: () => import('@/views/plan/PlanForm.vue'),
          meta: { title: '新建计划', activeMenu: '/dashboard/plan' }
        },
        {
          path: 'plan/edit/:id',
          name: 'PlanEdit',
          component: () => import('@/views/plan/PlanForm.vue'),
          meta: { title: '编辑计划', activeMenu: '/dashboard/plan' }
        },
        {
          path: 'report',
          name: 'Report',
          component: () => import('@/views/report/index.vue'),
          meta: { title: '播控统计报表', activeMenu: '/dashboard/report' }
        },
        {
          path: 'user',
          name: 'UserManagement',
          component: () => import('@/views/user/index.vue'),
          meta: { title: '账号与权限', activeMenu: '/dashboard/user', requiresAdmin: true }
        }
      ]
    },
    {
      path: '/',
      redirect: '/dashboard'
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard/home'
    }
  ]
})

router.beforeEach((to, _from, next) => {
  if (to.meta.standalone) {
    next()
    return
  }
  const userStore = useUserStore()
  if (to.meta.requiresAuth && !userStore.isLoggedIn()) {
    next('/login')
    return
  }
  if (to.path === '/login' && userStore.isLoggedIn()) {
    next('/dashboard')
    return
  }
  if (to.meta.requiresAdmin && !userStore.isAdmin) {
    ElMessage.warning('该页面仅管理员可访问')
    next('/dashboard/home')
    return
  }
  next()
})

export default router
