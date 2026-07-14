import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', noAuth: true }
  },
  {
    path: '/',
    component: () => import('@/layout/index.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '仪表盘', icon: 'Odometer' }
      },
      {
        path: 'user',
        name: 'UserManage',
        component: () => import('@/views/user/index.vue'),
        meta: { title: '用户管理', icon: 'User', perm: 'sys:user:list' }
      },
      {
        path: 'role',
        name: 'RoleManage',
        component: () => import('@/views/role/index.vue'),
        meta: { title: '角色管理', icon: 'UserFilled', perm: 'sys:role:list' }
      },
      {
        path: 'menu',
        name: 'MenuManage',
        component: () => import('@/views/menu/index.vue'),
        meta: { title: '菜单管理', icon: 'Menu', perm: 'sys:menu:list' }
      },
      {
        path: 'goods',
        name: 'GoodsManage',
        component: () => import('@/views/goods/index.vue'),
        meta: { title: '商品管理', icon: 'Goods', perm: 'goods:list' }
      },
      {
        path: 'order',
        name: 'OrderManage',
        component: () => import('@/views/order/index.vue'),
        meta: { title: '订单管理', icon: 'Tickets', perm: 'order:list' }
      },
      {
        path: 'ai-template',
        name: 'AiTemplate',
        component: () => import('@/views/ai/template.vue'),
        meta: { title: 'AI 提示词模板', icon: 'Document', perm: 'ai:template:list' }
      },
      {
        path: 'ai-conversation',
        name: 'AiConversation',
        component: () => import('@/views/ai/conversation.vue'),
        meta: { title: 'AI 对话日志', icon: 'ChatDotRound', perm: 'ai:log:list' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：未登录跳转登录页，无权限跳转仪表盘
router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} - 管理后台` : '管理后台'
  const userStore = useUserStore()
  if (to.meta.noAuth) {
    next()
    return
  }
  if (!userStore.token) {
    next({ name: 'Login', query: { redirect: to.fullPath } })
    return
  }
  // 权限校验：路由配置了 perm 且用户无该权限时，重定向到仪表盘
  if (to.meta.perm) {
    const perms = userStore.userInfo?.perms || []
    if (perms.length > 0 && !perms.includes(to.meta.perm)) {
      next({ name: 'Dashboard' })
      return
    }
  }
  next()
})

export default router
