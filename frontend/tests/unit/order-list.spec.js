import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'

// 模拟采购接口
vi.mock('@/api/purchase', () => ({
  pagePurOrders: vi.fn(),
  getPurOrder: vi.fn(),
  createPurOrder: vi.fn(),
  updatePurOrder: vi.fn(),
  deletePurOrder: vi.fn(),
  auditPurOrder: vi.fn(() => Promise.resolve()),
  voidPurOrder: vi.fn(() => Promise.resolve()),
  getPurReturnable: vi.fn(),
  payPurOrder: vi.fn(() => Promise.resolve()),
  pagePurReturns: vi.fn(),
  getPurReturn: vi.fn(),
  createPurReturn: vi.fn(),
  updatePurReturn: vi.fn(),
  deletePurReturn: vi.fn(),
  auditPurReturn: vi.fn(),
  voidPurReturn: vi.fn()
}))

// 采购页面引用的下拉组件依赖基础资料接口
vi.mock('@/api/basic', () => ({
  supplierOptions: vi.fn(() => Promise.resolve([])),
  customerOptions: vi.fn(() => Promise.resolve([])),
  warehouseOptions: vi.fn(() => Promise.resolve([])),
  productOptions: vi.fn(() => Promise.resolve([])),
  pageProducts: vi.fn(() => Promise.resolve({ list: [], total: 0 })),
  getCategoryTree: vi.fn(() => Promise.resolve([]))
}))

vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessageBox: {
      ...actual.ElMessageBox,
      confirm: vi.fn(() => Promise.resolve('confirm')),
      prompt: vi.fn(() => Promise.resolve({ value: '100' }))
    },
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as purchaseApi from '@/api/purchase'
import PayDialog from '@/components/PayDialog.vue'
import PurchaseOrderList from '@/views/purchase/order/index.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'
import { createRouter, createMemoryHistory } from 'vue-router'

const ORDERS = [
  {
    id: 1, orderNo: 'CG202612180001', supplierId: 1, supplierName: '华润饮料供应商', warehouseId: 1, warehouseName: '主仓库',
    orderDate: '2026-12-18', handlerName: '采购员小张', totalQty: 10, totalAmount: 100,
    paidAmount: 0, status: 0, statusName: '草稿', remark: '', createTime: '2026-12-18 10:00:00'
  },
  {
    id: 2, orderNo: 'CG202612180002', supplierId: 1, supplierName: '华润饮料供应商', warehouseId: 1, warehouseName: '主仓库',
    orderDate: '2026-12-18', handlerName: '采购员小张', totalQty: 20, totalAmount: 250,
    paidAmount: 50, status: 1, statusName: '已入库', remark: '', createTime: '2026-12-18 11:00:00'
  }
]

/** 创建内存路由（页面中会调用 router.push 跳详情） */
function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div/>' } },
      { path: '/purchase/order', component: { template: '<div/>' } },
      { path: '/purchase/order/create', component: { template: '<div/>' } },
      { path: '/purchase/order/:id', component: { template: '<div/>' } },
      { path: '/purchase/order/:id/edit', component: { template: '<div/>' } }
    ]
  })
}

/** 挂载采购入库列表页 */
async function mountList(perms = null, roles = ['ADMIN']) {
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = roles
  userStore.perms = perms || []
  const router = makeRouter()
  await router.push('/purchase/order')
  await router.isReady()
  const wrapper = mount(PurchaseOrderList, {
    global: { plugins: [pinia, ElementPlus, router], directives: { hasPerm } }
  })
  await flushPromises()
  return { wrapper, router }
}

describe('views/purchase/order 列表', () => {
  beforeEach(() => {
    purchaseApi.pagePurOrders.mockReset()
    purchaseApi.pagePurOrders.mockResolvedValue({ list: ORDERS, total: 2, pageNum: 1, pageSize: 10 })
    purchaseApi.auditPurOrder.mockClear()
    purchaseApi.deletePurOrder.mockClear()
    purchaseApi.voidPurOrder.mockClear()
  })

  it('挂载后加载列表并渲染单号、供应商与状态标签', async () => {
    const { wrapper } = await mountList()
    expect(purchaseApi.pagePurOrders).toHaveBeenCalled()
    expect(wrapper.text()).toContain('CG202612180001')
    expect(wrapper.text()).toContain('华润饮料供应商')
    expect(wrapper.text()).toContain('草稿')
    expect(wrapper.text()).toContain('已入库')
  })

  it('状态筛选：选择「已入库」查询时带 status=1 重新请求并回到第 1 页', async () => {
    const { wrapper } = await mountList()
    purchaseApi.pagePurOrders.mockClear()
    // 找到状态筛选的下拉并用组件事件直接更新
    const selects = wrapper.findAllComponents({ name: 'ElSelect' })
    const statusSelect = selects.find((c) => c.props('placeholder') === '单据状态' || c.props('placeholder') === '全部状态') || selects[0]
    await statusSelect.vm.$emit('update:modelValue', 1)
    await flushPromises()
    const searchBtn = wrapper.find('.search-btn')
    await searchBtn.trigger('click')
    await flushPromises()
    expect(purchaseApi.pagePurOrders).toHaveBeenLastCalledWith(expect.objectContaining({ status: 1, pageNum: 1 }))
  })

  it('审核：确认后调用 auditPurOrder 并刷新列表', async () => {
    const { wrapper } = await mountList()
    purchaseApi.pagePurOrders.mockClear()
    // 第 1 行为草稿，显示审核按钮
    const auditBtn = wrapper.find('.audit-btn')
    expect(auditBtn.exists()).toBe(true)
    await auditBtn.trigger('click')
    await flushPromises()
    expect(purchaseApi.auditPurOrder).toHaveBeenCalledWith(1)
    expect(purchaseApi.pagePurOrders).toHaveBeenCalled()
  })

  it('无权限的 SALES 角色不渲染新增、审核、作废、付款按钮', async () => {
    const { wrapper } = await mountList([], ['SALES'])
    // 只有查看按钮
    expect(wrapper.find('.audit-btn').exists()).toBe(false)
    expect(wrapper.find('.void-btn').exists()).toBe(false)
    expect(wrapper.find('.del-btn').exists()).toBe(false)
    expect(wrapper.find('.pay-btn').exists()).toBe(false)
  })
})

describe('components/PayDialog 收付款弹窗', () => {
  it('显示未收金额上限，超过上限时校验失败不调用接口，合法金额调用对应接口', async () => {
    const payFn = vi.fn(() => Promise.resolve(1))
    const wrapper = mount(PayDialog, {
      props: {
        modelValue: true,
        type: 'pay',
        maxAmount: 150,
        submitFn: payFn
      },
      global: { plugins: [ElementPlus] }
    })
    await flushPromises()
    expect(wrapper.text()).toContain('150.00')

    // 输入超过未付金额 200 → 校验失败，不调用接口
    const amountInput = wrapper.find('.pay-amount input')
    expect(amountInput.exists()).toBe(true)
    await amountInput.setValue('200')
    await amountInput.trigger('change')
    await wrapper.find('.pay-submit-btn').trigger('click')
    await flushPromises()
    expect(payFn).not.toHaveBeenCalled()

    // 合法金额 100 → 调用接口
    await amountInput.setValue('100')
    await amountInput.trigger('change')
    await wrapper.find('.pay-submit-btn').trigger('click')
    await flushPromises()
    expect(payFn).toHaveBeenCalledWith(expect.objectContaining({ amount: 100 }))
  })
})
