import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { tokenStore } from '@/api/http'

const routes = [
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { public: true, title: '登录' } },
  {
    path: '/',
    component: () => import('@/layouts/AppLayout.vue'),
    children: [
      { path: '', name: 'Home', redirect: '/dashboard' },
      { path: 'platform/dashboard', component: () => import('@/views/platform/Dashboard.vue'), meta: { title: '平台概览', perm: 'platform:dashboard:view', platform: true } },
      { path: 'platform/tenants', component: () => import('@/views/platform/Tenants.vue'), meta: { title: '租户管理', perm: 'platform:tenant:list', platform: true } },
      { path: 'platform/plans', component: () => import('@/views/platform/Plans.vue'), meta: { title: '套餐管理', perm: 'platform:plan:list', platform: true } },
      { path: 'platform/logs', component: () => import('@/views/platform/Logs.vue'), meta: { title: '平台日志', perm: 'platform:log:list', platform: true } },

      { path: 'dashboard', component: () => import('@/views/dashboard/Index.vue'), meta: { title: '经营驾驶舱', perm: 'dashboard:view' } },
      { path: 'crm/customers', component: () => import('@/views/crm/Customers.vue'), meta: { title: '客户列表', perm: 'crm:customer:list' } },
      { path: 'crm/follow-ups', component: () => import('@/views/crm/FollowUps.vue'), meta: { title: '客户回访', perm: 'crm:followup:list' } },
      { path: 'appointments', component: () => import('@/views/appointment/Index.vue'), meta: { title: '预约管理', perm: 'appointment:list' } },
      { path: 'schedules', component: () => import('@/views/schedule/Index.vue'), meta: { title: '员工排班', perm: 'schedule:list' } },
      { path: 'stores', component: () => import('@/views/store/Index.vue'), meta: { title: '门店管理', perm: 'store:list' } },
      { path: 'services', component: () => import('@/views/service/Index.vue'), meta: { title: '服务项目', perm: 'service:list' } },
      { path: 'employees', component: () => import('@/views/employee/Index.vue'), meta: { title: '员工管理', perm: 'employee:list' } },
      { path: 'members', component: () => import('@/views/member/Index.vue'), meta: { title: '会员管理', perm: 'member:list' } },
      { path: 'marketing', component: () => import('@/views/marketing/Index.vue'), meta: { title: '营销管理', perm: 'marketing:list' } },
      { path: 'cashier', component: () => import('@/views/cashier/Index.vue'), meta: { title: '收银开单', perm: 'order:cashier' } },
      { path: 'orders', component: () => import('@/views/order/Index.vue'), meta: { title: '订单管理', perm: 'order:list' } },
      { path: 'refunds', component: () => import('@/views/order/Refunds.vue'), meta: { title: '退款管理', perm: 'refund:list' } },
      { path: 'performance', component: () => import('@/views/finance/Performance.vue'), meta: { title: '员工业绩', perm: 'commission:view' } },
      { path: 'settlements', component: () => import('@/views/finance/Settlements.vue'), meta: { title: '提成结算', perm: 'commission:settle' } },
      { path: 'finance-report', component: () => import('@/views/finance/Index.vue'), meta: { title: '财务报表', perm: 'finance:view' } },
      { path: 'inventory', component: () => import('@/views/inventory/Index.vue'), meta: { title: '库存管理', perm: 'inventory:list' } },
      { path: 'ai', component: () => import('@/views/ai/Index.vue'), meta: { title: 'AI 智能分析', perm: 'ai:view' } },
      { path: 'system/users', component: () => import('@/views/system/Users.vue'), meta: { title: '用户管理', perm: 'system:user:list' } },
      { path: 'system/roles', component: () => import('@/views/system/Roles.vue'), meta: { title: '角色权限', perm: 'system:role:list' } },
      { path: 'system/menus', component: () => import('@/views/system/Menus.vue'), meta: { title: '菜单管理', perm: 'system:menu:list' } },
      { path: 'system/org', component: () => import('@/views/system/Org.vue'), meta: { title: '部门岗位', perm: 'system:dept:list' } },
      { path: 'system/config', component: () => import('@/views/system/Config.vue'), meta: { title: '字典与参数', perm: 'system:dict:list' } },
      { path: 'system/logs', component: () => import('@/views/system/Logs.vue'), meta: { title: '日志管理', perm: 'system:log:list' } },
      { path: 'system/files', component: () => import('@/views/system/Files.vue'), meta: { title: '文件管理', perm: 'system:file:list' } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  const token = tokenStore.access
  if (to.meta.public) {
    if (token && to.path === '/login') return auth.isPlatform ? '/platform/dashboard' : '/dashboard'
    return true
  }
  if (!token) return { path: '/login', query: { redirect: to.fullPath } }
  if (!auth.loaded) {
    try {
      await auth.fetchMe()
    } catch {
      return { path: '/login' }
    }
  }
  if (to.meta.platform && !auth.isPlatform) return '/dashboard'
  if (!to.meta.platform && to.meta.perm && auth.isPlatform) {
    // 平台管理员访问租户页面时回到平台概览
    return '/platform/dashboard'
  }
  if (to.meta.perm && !auth.hasPerm(to.meta.perm as string)) {
    return auth.isPlatform ? '/platform/dashboard' : '/dashboard'
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  document.title = title ? `${title} · GlowDesk 美业云管家` : 'GlowDesk 美业云管家'
})

export default router
