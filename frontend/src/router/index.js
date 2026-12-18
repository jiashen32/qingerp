import { createRouter, createWebHistory } from 'vue-router'
import NProgress from 'nprogress'
import { getToken } from '@/utils/auth'
import { useUserStore, landingPath } from '@/stores/user'

// 关闭 NProgress 右上角加载圈
NProgress.configure({ showSpinner: false })

/**
 * 页面组件懒加载映射：`import.meta.glob` 收集 src/views 下全部 .vue 文件，
 * 路由表用组件路径字符串声明，未创建的页面回退到 404 页（任务 11–13 逐步补齐）。
 */
const viewModules = import.meta.glob('../views/**/*.vue')

/**
 * 将组件相对路径解析为懒加载函数。
 * @param {string} name 相对 src/views 的组件路径（不含 .vue），如 `dashboard/index`
 * @returns {Function} 路由组件加载函数
 */
function view(name) {
  const key = `../views/${name}.vue`
  const loader = viewModules[key]
  if (loader) return loader
  return () => import('@/views/error/404.vue')
}

/**
 * 静态完整路由表（设计 §10.1），meta 字段：
 * - title: 页面标题（面包屑与 document.title）
 * - perm: 访问所需权限码（不满足跳 /403）
 * - icon: 侧边栏图标（后端菜单树优先）
 * - hidden: 不在侧边栏展示
 * - public: 无需登录即可访问
 * - activeMenu: 详情/表单页高亮的侧边栏菜单路径
 */
export const routes = [
  {
    path: '/login',
    name: 'Login',
    component: view('login/index'),
    meta: { title: '登录', public: true, hidden: true }
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: view('error/403'),
    meta: { title: '无权限', public: true, hidden: true }
  },
  {
    path: '/404',
    name: 'NotFound',
    component: view('error/404'),
    meta: { title: '页面不存在', public: true, hidden: true }
  },
  {
    path: '/',
    component: () => import('@/layout/Layout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: view('dashboard/index'),
        meta: { title: '首页', hidden: true }
      },
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: view('dashboard/index'),
        meta: { title: '经营看板', perm: 'report:dashboard:view', icon: 'Odometer' }
      },

      /* ---------------- 基础资料 ---------------- */
      {
        path: 'basic/category',
        name: 'BasicCategory',
        component: view('basic/category/index'),
        meta: { title: '商品分类', perm: 'basic:category:list', icon: 'FolderOpened' }
      },
      {
        path: 'basic/product',
        name: 'BasicProduct',
        component: view('basic/product/index'),
        meta: { title: '商品管理', perm: 'basic:product:list', icon: 'GoodsFilled' }
      },
      {
        path: 'basic/customer',
        name: 'BasicCustomer',
        component: view('basic/customer/index'),
        meta: { title: '客户管理', perm: 'basic:customer:list', icon: 'UserFilled' }
      },
      {
        path: 'basic/supplier',
        name: 'BasicSupplier',
        component: view('basic/supplier/index'),
        meta: { title: '供应商管理', perm: 'basic:supplier:list', icon: 'OfficeBuilding' }
      },
      {
        path: 'basic/warehouse',
        name: 'BasicWarehouse',
        component: view('basic/warehouse/index'),
        meta: { title: '仓库管理', perm: 'basic:warehouse:list', icon: 'House' }
      },

      /* ---------------- 采购管理 ---------------- */
      {
        path: 'purchase/order',
        name: 'PurchaseOrder',
        component: view('purchase/order/index'),
        meta: { title: '采购入库', perm: 'purchase:order:list', icon: 'Download' }
      },
      {
        path: 'purchase/order/create',
        name: 'PurchaseOrderCreate',
        component: view('purchase/order/form'),
        meta: { title: '新建采购入库单', perm: 'purchase:order:add', hidden: true, activeMenu: '/purchase/order' }
      },
      {
        path: 'purchase/order/:id/edit',
        name: 'PurchaseOrderEdit',
        component: view('purchase/order/form'),
        meta: { title: '编辑采购入库单', perm: 'purchase:order:edit', hidden: true, activeMenu: '/purchase/order' }
      },
      {
        path: 'purchase/order/:id',
        name: 'PurchaseOrderDetail',
        component: view('purchase/order/detail'),
        meta: { title: '采购入库单详情', perm: 'purchase:order:list', hidden: true, activeMenu: '/purchase/order' }
      },
      {
        path: 'purchase/return',
        name: 'PurchaseReturn',
        component: view('purchase/return/index'),
        meta: { title: '采购退货', perm: 'purchase:return:list', icon: 'RefreshLeft' }
      },
      {
        path: 'purchase/return/create',
        name: 'PurchaseReturnCreate',
        component: view('purchase/return/form'),
        meta: { title: '新建采购退货单', perm: 'purchase:return:add', hidden: true, activeMenu: '/purchase/return' }
      },
      {
        path: 'purchase/return/:id/edit',
        name: 'PurchaseReturnEdit',
        component: view('purchase/return/form'),
        meta: { title: '编辑采购退货单', perm: 'purchase:return:edit', hidden: true, activeMenu: '/purchase/return' }
      },
      {
        path: 'purchase/return/:id',
        name: 'PurchaseReturnDetail',
        component: view('purchase/return/detail'),
        meta: { title: '采购退货单详情', perm: 'purchase:return:list', hidden: true, activeMenu: '/purchase/return' }
      },

      /* ---------------- 销售管理 ---------------- */
      {
        path: 'sales/order',
        name: 'SalesOrder',
        component: view('sales/order/index'),
        meta: { title: '销售出库', perm: 'sales:order:list', icon: 'Upload' }
      },
      {
        path: 'sales/order/create',
        name: 'SalesOrderCreate',
        component: view('sales/order/form'),
        meta: { title: '新建销售出库单', perm: 'sales:order:add', hidden: true, activeMenu: '/sales/order' }
      },
      {
        path: 'sales/order/:id/edit',
        name: 'SalesOrderEdit',
        component: view('sales/order/form'),
        meta: { title: '编辑销售出库单', perm: 'sales:order:edit', hidden: true, activeMenu: '/sales/order' }
      },
      {
        path: 'sales/order/:id',
        name: 'SalesOrderDetail',
        component: view('sales/order/detail'),
        meta: { title: '销售出库单详情', perm: 'sales:order:list', hidden: true, activeMenu: '/sales/order' }
      },
      {
        path: 'sales/return',
        name: 'SalesReturn',
        component: view('sales/return/index'),
        meta: { title: '销售退货', perm: 'sales:return:list', icon: 'RefreshRight' }
      },
      {
        path: 'sales/return/create',
        name: 'SalesReturnCreate',
        component: view('sales/return/form'),
        meta: { title: '新建销售退货单', perm: 'sales:return:add', hidden: true, activeMenu: '/sales/return' }
      },
      {
        path: 'sales/return/:id/edit',
        name: 'SalesReturnEdit',
        component: view('sales/return/form'),
        meta: { title: '编辑销售退货单', perm: 'sales:return:edit', hidden: true, activeMenu: '/sales/return' }
      },
      {
        path: 'sales/return/:id',
        name: 'SalesReturnDetail',
        component: view('sales/return/detail'),
        meta: { title: '销售退货单详情', perm: 'sales:return:list', hidden: true, activeMenu: '/sales/return' }
      },

      /* ---------------- 库存管理 ---------------- */
      {
        path: 'inventory/stock',
        name: 'InventoryStock',
        component: view('inventory/stock/index'),
        meta: { title: '库存查询', perm: 'inventory:stock:list', icon: 'Search' }
      },
      {
        path: 'inventory/flow',
        name: 'InventoryFlow',
        component: view('inventory/flow/index'),
        meta: { title: '库存流水', perm: 'inventory:flow:list', icon: 'List' }
      },
      {
        path: 'inventory/adjust',
        name: 'InventoryAdjust',
        component: view('inventory/adjust/index'),
        meta: { title: '库存调整', perm: 'inventory:adjust:list', icon: 'EditPen' }
      },
      {
        path: 'inventory/adjust/create',
        name: 'InventoryAdjustCreate',
        component: view('inventory/adjust/form'),
        meta: { title: '新建库存调整单', perm: 'inventory:adjust:add', hidden: true, activeMenu: '/inventory/adjust' }
      },
      {
        path: 'inventory/adjust/:id/edit',
        name: 'InventoryAdjustEdit',
        component: view('inventory/adjust/form'),
        meta: { title: '编辑库存调整单', perm: 'inventory:adjust:edit', hidden: true, activeMenu: '/inventory/adjust' }
      },
      {
        path: 'inventory/adjust/:id',
        name: 'InventoryAdjustDetail',
        component: view('inventory/adjust/detail'),
        meta: { title: '库存调整单详情', perm: 'inventory:adjust:list', hidden: true, activeMenu: '/inventory/adjust' }
      },
      {
        path: 'inventory/check',
        name: 'InventoryCheck',
        component: view('inventory/check/index'),
        meta: { title: '库存盘点', perm: 'inventory:check:list', icon: 'Finished' }
      },
      {
        path: 'inventory/check/:id',
        name: 'InventoryCheckDetail',
        component: view('inventory/check/detail'),
        meta: { title: '库存盘点详情', perm: 'inventory:check:list', hidden: true, activeMenu: '/inventory/check' }
      },
      {
        path: 'inventory/transfer',
        name: 'InventoryTransfer',
        component: view('inventory/transfer/index'),
        meta: { title: '库存调拨', perm: 'inventory:transfer:list', icon: 'Switch' }
      },
      {
        path: 'inventory/transfer/create',
        name: 'InventoryTransferCreate',
        component: view('inventory/transfer/form'),
        meta: { title: '新建库存调拨单', perm: 'inventory:transfer:add', hidden: true, activeMenu: '/inventory/transfer' }
      },
      {
        path: 'inventory/transfer/:id/edit',
        name: 'InventoryTransferEdit',
        component: view('inventory/transfer/form'),
        meta: { title: '编辑库存调拨单', perm: 'inventory:transfer:edit', hidden: true, activeMenu: '/inventory/transfer' }
      },
      {
        path: 'inventory/transfer/:id',
        name: 'InventoryTransferDetail',
        component: view('inventory/transfer/detail'),
        meta: { title: '库存调拨单详情', perm: 'inventory:transfer:list', hidden: true, activeMenu: '/inventory/transfer' }
      },
      {
        path: 'inventory/warning',
        name: 'InventoryWarning',
        component: view('inventory/warning/index'),
        meta: { title: '库存预警', perm: 'inventory:warning:list', icon: 'Warning' }
      },

      /* ---------------- 报表中心 ---------------- */
      {
        path: 'report/stock-summary',
        name: 'ReportStockSummary',
        component: view('report/stock-summary/index'),
        meta: { title: '进销存汇总', perm: 'report:stock:view', icon: 'Histogram' }
      },
      {
        path: 'report/sales',
        name: 'ReportSales',
        component: view('report/sales/index'),
        meta: { title: '销售报表', perm: 'report:sales:view', icon: 'TrendCharts' }
      },
      {
        path: 'report/purchase',
        name: 'ReportPurchase',
        component: view('report/purchase/index'),
        meta: { title: '采购报表', perm: 'report:purchase:view', icon: 'PieChart' }
      },
      {
        path: 'report/profit',
        name: 'ReportProfit',
        component: view('report/profit/index'),
        meta: { title: '毛利报表', perm: 'report:profit:view', icon: 'Coin' }
      },
      {
        path: 'report/receivable',
        name: 'ReportReceivable',
        component: view('report/receivable/index'),
        meta: { title: '应收应付', perm: 'report:receivable:view', icon: 'Wallet' }
      },

      /* ---------------- 财务管理 ---------------- */
      {
        path: 'finance/payment',
        name: 'FinancePayment',
        component: view('finance/payment/index'),
        meta: { title: '收付款记录', perm: 'finance:payment:list', icon: 'Tickets' }
      },

      /* ---------------- 系统管理 ---------------- */
      {
        path: 'system/user',
        name: 'SystemUser',
        component: view('system/user/index'),
        meta: { title: '用户管理', perm: 'system:user:list', icon: 'User' }
      },
      {
        path: 'system/role',
        name: 'SystemRole',
        component: view('system/role/index'),
        meta: { title: '角色管理', perm: 'system:role:list', icon: 'Avatar' }
      },
      {
        path: 'system/menu',
        name: 'SystemMenu',
        component: view('system/menu/index'),
        meta: { title: '菜单管理', perm: 'system:menu:list', icon: 'Menu' }
      },
      {
        path: 'system/operlog',
        name: 'SystemOperlog',
        component: view('system/operlog/index'),
        meta: { title: '操作日志', perm: 'system:operlog:list', icon: 'Document' }
      },
      {
        path: 'system/loginlog',
        name: 'SystemLoginlog',
        component: view('system/loginlog/index'),
        meta: { title: '登录日志', perm: 'system:loginlog:list', icon: 'Key' }
      },

      /* ---------------- 个人中心 ---------------- */
      {
        path: 'profile',
        name: 'Profile',
        component: view('profile/index'),
        meta: { title: '个人中心', hidden: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFoundCatchAll',
    component: view('error/404'),
    meta: { title: '页面不存在', public: true, hidden: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

/**
 * 全局前置守卫：
 * 1. 未登录（无 token）访问受保护路由 → /login（携带 redirect）
 * 2. 已登录访问 /login → 落地页
 * 3. 首次进入拉取用户信息（角色、权限、菜单），失败则清登录态回登录页
 * 4. `/` → 按角色落地页（设计 §4.4）
 * 5. 路由 meta.perm 不在权限集合 → /403
 */
router.beforeEach(async (to) => {
  NProgress.start()
  const userStore = useUserStore()
  const token = userStore.token || getToken()

  if (to.meta.public) {
    if (token && to.path === '/login') {
      return userStore.infoLoaded ? userStore.landingPath() : '/'
    }
    return true
  }

  if (!token) {
    return {
      path: '/login',
      query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {}
    }
  }

  if (!userStore.infoLoaded) {
    try {
      await userStore.fetchInfo()
    } catch (e) {
      userStore.clearAuth()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }

  if (to.path === '/') {
    return userStore.landingPath()
  }

  const need = to.meta.perm
  if (need && !userStore.hasPerm(need)) {
    return '/403'
  }

  return true
})

// 全局后置守卫：结束进度条并设置文档标题
router.afterEach((to) => {
  NProgress.done()
  const title = to.meta && to.meta.title
  document.title = title ? `${title} - 轻舟进销存 LightERP` : '轻舟进销存 LightERP'
})

// 路由异常时也要结束进度条
router.onError(() => {
  NProgress.done()
})

export { landingPath }
export default router
