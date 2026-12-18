import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import { createRouter, createMemoryHistory } from 'vue-router'

// 模拟报表接口
vi.mock('@/api/report', () => ({
  getDashboard: vi.fn(),
  getBrief: vi.fn(),
  getStockSummary: vi.fn(),
  getSalesReport: vi.fn(),
  getPurchaseReport: vi.fn(),
  getProfitReport: vi.fn(),
  getReceivable: vi.fn(),
  getCustomerReceivableDetails: vi.fn(),
  getSupplierReceivableDetails: vi.fn(),
  exportReport: vi.fn(),
  REPORT_EXPORT_NAMES: {
    sales: '销售报表',
    purchase: '采购报表',
    profit: '毛利报表',
    'stock-summary': '进销存汇总',
    receivable: '应收应付'
  }
}))

// 基础资料（仓库下拉等）
vi.mock('@/api/basic', () => ({
  productOptions: vi.fn(() => Promise.resolve([])),
  customerOptions: vi.fn(() => Promise.resolve([])),
  supplierOptions: vi.fn(() => Promise.resolve([])),
  warehouseOptions: vi.fn(() => Promise.resolve([])),
  pageProducts: vi.fn(() => Promise.resolve({ list: [], total: 0 })),
  getCategoryTree: vi.fn(() => Promise.resolve([]))
}))

// 下载工具：避免真实创建 Blob URL 与 a.click
vi.mock('@/utils/download', () => ({
  downloadBlob: vi.fn(() => '导出文件.xlsx'),
  filenameFromHeaders: vi.fn(() => '')
}))

vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as reportApi from '@/api/report'
import * as downloadUtil from '@/utils/download'
import SalesReport from '@/views/report/sales/index.vue'
import ReceivableReport from '@/views/report/receivable/index.vue'
import StockSummaryReport from '@/views/report/stock-summary/index.vue'
import Dashboard from '@/views/dashboard/index.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div/>' } },
      { path: '/dashboard', component: { template: '<div/>' } },
      { path: '/report/sales', component: { template: '<div/>' } },
      { path: '/report/stock-summary', component: { template: '<div/>' } },
      { path: '/report/receivable', component: { template: '<div/>' } },
      { path: '/inventory/warning', component: { template: '<div/>' } },
      { path: '/purchase/order/:id', component: { template: '<div/>' } },
      { path: '/sales/order/:id', component: { template: '<div/>' } }
    ]
  })
}

/** 挂载页面（ADMIN 角色拥有全部权限） */
async function mountPage(component, path = '/') {
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = ['ADMIN']
  const router = makeRouter()
  await router.push(path)
  await router.isReady()
  const wrapper = mount(component, {
    global: {
      plugins: [pinia, ElementPlus, router],
      directives: { hasPerm },
      stubs: {
        LineBarChart: { template: '<div class="stub-line-bar-chart" />' },
        PieChart: { template: '<div class="stub-pie-chart" />' },
        BarChart: { template: '<div class="stub-bar-chart" />' }
      }
    }
  })
  await flushPromises()
  return { wrapper, router }
}

const SALES_ROWS = [
  { name: '可口可乐', qty: 20, amount: 120, orderCount: 2 },
  { name: '乐事薯片', qty: 10, amount: 80, orderCount: 1 }
]

describe('views/report 报表页面', () => {
  beforeEach(() => {
    reportApi.getSalesReport.mockReset()
    reportApi.getSalesReport.mockResolvedValue(SALES_ROWS)
    reportApi.exportReport.mockReset()
    reportApi.exportReport.mockResolvedValue({ data: new Blob(['x']), headers: {} })
    reportApi.getStockSummary.mockReset()
    reportApi.getStockSummary.mockResolvedValue({ list: [], total: 0, pageNum: 1, pageSize: 10, summary: {} })
    reportApi.getReceivable.mockReset()
    reportApi.getReceivable.mockResolvedValue({ list: [], totalBalance: 0 })
    reportApi.getCustomerReceivableDetails.mockReset()
    reportApi.getSupplierReceivableDetails.mockReset()
    downloadUtil.downloadBlob.mockClear()
  })

  it('销售报表：挂载默认按商品维度请求并渲染表格行', async () => {
    const { wrapper } = await mountPage(SalesReport, '/report/sales')
    expect(reportApi.getSalesReport).toHaveBeenCalledWith(expect.objectContaining({ groupBy: 'product' }))
    expect(wrapper.text()).toContain('可口可乐')
    expect(wrapper.text()).toContain('乐事薯片')
  })

  it('销售报表：切换分组维度后按新 groupBy 重新请求', async () => {
    const { wrapper } = await mountPage(SalesReport, '/report/sales')
    reportApi.getSalesReport.mockClear()
    const radioGroup = wrapper.findComponent({ name: 'ElRadioGroup' })
    expect(radioGroup.exists()).toBe(true)
    await radioGroup.vm.$emit('update:modelValue', 'customer')
    await flushPromises()
    expect(reportApi.getSalesReport).toHaveBeenLastCalledWith(expect.objectContaining({ groupBy: 'customer' }))
    await radioGroup.vm.$emit('change', 'customer')
    await flushPromises()
  })

  it('报表导出：点击导出按钮调用 exportReport 并通过 downloadBlob 下载', async () => {
    const { wrapper } = await mountPage(SalesReport, '/report/sales')
    const exportBtn = wrapper.find('.export-btn')
    expect(exportBtn.exists()).toBe(true)
    await exportBtn.trigger('click')
    await flushPromises()
    expect(reportApi.exportReport).toHaveBeenCalledWith('sales', expect.objectContaining({ groupBy: 'product' }))
    expect(downloadUtil.downloadBlob).toHaveBeenCalled()
  })

  it('应收应付：点击客户行打开抽屉并渲染明细行序列', async () => {
    reportApi.getReceivable.mockResolvedValue({
      list: [
        { partnerId: 1, code: 'C001', name: '张三超市', initAmount: 0, orderAmount: 500, returnAmount: 0, settledAmount: 200, balance: 300 }
      ],
      totalBalance: 300
    })
    reportApi.getCustomerReceivableDetails.mockResolvedValue([
      { date: '2026-12-18', type: '销售出库', no: 'XS202612180001', amount: 500, settled: 200, balance: 300 },
      { date: '2026-12-19', type: '收款', no: 'SK202612190001', amount: -200, settled: 200, balance: 100 }
    ])
    const { wrapper } = await mountPage(ReceivableReport, '/report/receivable')
    expect(wrapper.text()).toContain('张三超市')
    // 点击该客户行
    const row = wrapper.findAll('.el-table__body tr').find((tr) => tr.text().includes('张三超市'))
    expect(row).toBeTruthy()
    await row.trigger('click')
    await flushPromises()
    expect(reportApi.getCustomerReceivableDetails).toHaveBeenCalledWith(1)
    const drawer = document.body.querySelector('.el-drawer')
    expect(drawer).toBeTruthy()
    expect(drawer.textContent).toContain('XS202612180001')
    expect(drawer.textContent).toContain('SK202612190001')
  })

  it('进销存汇总：渲染明细与合计行', async () => {
    reportApi.getStockSummary.mockResolvedValue({
      list: [
        { warehouseId: 1, warehouseName: '主仓库', productId: 1, productName: '可口可乐', spec: '500ml', unit: '瓶', beginQty: 0, beginAmount: 0, inQty: 10, inAmount: 25, outQty: 4, outAmount: 12, endQty: 6, endAmount: 13 }
      ],
      total: 1,
      pageNum: 1,
      pageSize: 10,
      summary: { beginQty: 0, beginAmount: 0, inQty: 10, inAmount: 25, outQty: 4, outAmount: 12, endQty: 6, endAmount: 13 }
    })
    const { wrapper } = await mountPage(StockSummaryReport, '/report/stock-summary')
    expect(reportApi.getStockSummary).toHaveBeenCalled()
    expect(wrapper.text()).toContain('主仓库')
    expect(wrapper.text()).toContain('可口可乐')
    expect(wrapper.find('.summary-row').exists()).toBe(true)
    expect(wrapper.find('.summary-row').text()).toContain('13.00')
  })

  it('经营看板：渲染指标卡与最近单据', async () => {
    reportApi.getDashboard.mockResolvedValue({
      todaySales: 100,
      todayPurchase: 60,
      monthSales: 1000,
      monthPurchase: 600,
      monthProfit: 400,
      stockValue: 2000,
      warningCount: 3,
      receivableTotal: 500,
      payableTotal: 300,
      trend: [{ date: '2026-12-19', salesAmount: 100, purchaseAmount: 60 }],
      topProducts: [{ productName: '可口可乐', qty: 20, amount: 120 }],
      recentOrders: [
        { type: 'purchase', id: 1, no: 'CG202612180001', partnerName: '华润饮料供应商', amount: 100, status: 1, createTime: '2026-12-18 10:00:00' }
      ]
    })
    const { wrapper } = await mountPage(Dashboard, '/dashboard')
    expect(reportApi.getDashboard).toHaveBeenCalled()
    expect(wrapper.text()).toContain('1,000.00')
    expect(wrapper.text()).toContain('CG202612180001')
    expect(wrapper.text()).toContain('华润饮料供应商')
    expect(wrapper.find('.warning-card').exists()).toBe(true)
  })
})
