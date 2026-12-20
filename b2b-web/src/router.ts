import { createRouter, createWebHistory } from 'vue-router'
import { auth, clearAuth, isAdmin } from './auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      component: () => import('./views/LoginView.vue'),
      meta: { public: true, title: '登录' },
    },
    {
      path: '/',
      component: () => import('./layouts/AdminLayout.vue'),
      children: [
        { path: '', redirect: '/tasks' },
        { path: 'tasks', component: () => import('./views/TasksView.vue'), meta: { title: '订单管理' } },
        { path: 'reviews', component: () => import('./views/ReviewsView.vue'), meta: { title: '评价管理' } },
        { path: 'customers', component: () => import('./views/CustomersView.vue'), meta: { title: '客户管理' } },
        { path: 'products', component: () => import('./views/ProductsView.vue'), meta: { title: '商品管理' } },
        { path: 'employees', component: () => import('./views/EmployeesView.vue'), meta: { title: '员工管理' } },
        { path: 'regions', component: () => import('./views/RegionsView.vue'), meta: { title: '区域管理' } },
        { path: 'vehicles', component: () => import('./views/VehiclesView.vue'), meta: { title: '车辆管理' } },
        { path: 'stock-logs', component: () => import('./views/StockLogsView.vue'), meta: { title: '库存流水' } },
        { path: 'system', component: () => import('./views/SystemView.vue'), meta: { title: '系统设置' } },
      ],
    },
  ],
})

router.beforeEach((to) => {
  if (to.meta.public) {
    return auth.token ? '/tasks' : true
  }
  if (!auth.token) return '/login'
  if (!isAdmin()) {
    clearAuth()
    return '/login'
  }
  return true
})

export default router
