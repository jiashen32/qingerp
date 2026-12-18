import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import { createRouter, createMemoryHistory } from 'vue-router'

// 模拟库存接口
vi.mock('@/api/inventory', () => ({
  pageStocks: vi.fn(),
  getProductStock: vi.fn(),
  pageFlows: vi.fn(),
  pageWarnings: vi.fn(),
  pageAdjusts: vi.fn(),
  getAdjust: vi.fn(),
  createAdjust: vi.fn(),
  updateAdjust: vi.fn(),
  deleteAdjust: vi.fn(),
  auditAdjust: vi.fn(),
  voidAdjust: vi.fn(),
  pageChecks: vi.fn(),
  getCheck: vi.fn(),
  createCheck: vi.fn(),
  saveCheckItems: vi.fn(() => Promise.resolve()),
  deleteCheck: vi.fn(),
  auditCheck: vi.fn(() => Promise.resolve()),
  voidCheck: vi.fn(),
  pageTransfers: vi.fn(),
  getTransfer: vi.fn(),
  createTransfer: vi.fn(),
  updateTransfer: vi.fn(),
  deleteTransfer: vi.fn(),
  auditTransfer: vi.fn(),
  voidTransfer: vi.fn()
}))

vi.mock('@/api/basic', () => ({
  productOptions: vi.fn(() => Promise.resolve([])),
  customerOptions: vi.fn(() => Promise.resolve([])),
  supplierOptions: vi.fn(() => Promise.resolve([])),
  warehouseOptions: vi.fn(() => Promise.resolve([])),
  pageProducts: vi.fn(() => Promise.resolve({ list: [], total: 0 })),
  getCategoryTree: vi.fn(() => Promise.resolve([]))
}))

vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessageBox: {
      ...actual.ElMessageBox,
      confirm: vi.fn(() => Promise.resolve('confirm'))
    },
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as inventoryApi from '@/api/inventory'
import CheckDetail from '@/views/inventory/check/detail.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

/** 草稿盘点单详情（两行明细，第 2 行实盘未填） */
function makeDetail(status = 0) {
  return {
    id: 5,
    checkNo: 'PD202612180001',
    warehouseId: 1,
    warehouseName: '主仓库',
    checkDate: '2026-12-18',
    status,
    statusName: status === 0 ? '草稿' : '已审核',
    remark: '',
    itemCount: 2,
    items: [
      { id: 11, productId: 1, skuNo: 'SKU001', productName: '可口可乐', spec: '500ml', unit: '瓶', bookQty: 10, actualQty: 10, diffQty: 0, costPrice: null, currentQty: 10 },
      { id: 12, productId: 2, skuNo: 'SKU002', productName: '乐事薯片', spec: '70g', unit: '袋', bookQty: 5, actualQty: null, diffQty: 0, costPrice: null, currentQty: 5 }
    ]
  }
}

function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div/>' } },
      { path: '/inventory/check', component: { template: '<div/>' } },
      { path: '/inventory/check/:id', component: { template: '<div/>' } }
    ]
  })
}

async function mountDetail(detail = makeDetail(0)) {
  inventoryApi.getCheck.mockResolvedValue(detail)
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = ['ADMIN']
  const router = makeRouter()
  await router.push('/inventory/check/5')
  await router.isReady()
  const wrapper = mount(CheckDetail, {
    props: { id: 5 },
    global: { plugins: [pinia, ElementPlus, router], directives: { hasPerm } }
  })
  await flushPromises()
  return { wrapper, router }
}

describe('views/inventory/check/detail', () => {
  beforeEach(() => {
    inventoryApi.getCheck.mockReset()
    inventoryApi.saveCheckItems.mockClear()
    inventoryApi.auditCheck.mockClear()
  })

  it('加载盘点单详情：渲染单号、仓库与账面数量', async () => {
    const { wrapper } = await mountDetail()
    expect(inventoryApi.getCheck).toHaveBeenCalledWith(5)
    expect(wrapper.text()).toContain('PD202612180001')
    expect(wrapper.text()).toContain('主仓库')
    expect(wrapper.text()).toContain('可口可乐')
    expect(wrapper.text()).toContain('乐事薯片')
  })

  it('修改实盘数量后实时重算差异并显示盘盈/盘亏标签', async () => {
    const { wrapper } = await mountDetail()
    const rows = wrapper.findAll('.check-row')
    expect(rows.length).toBe(2)

    // 第 1 行：账面 10，输入实盘 12 → 差异 +2.000 盘盈
    const input0 = rows[0].find('.actual-input input')
    await input0.setValue('12')
    await input0.trigger('input')
    await input0.trigger('change')
    await flushPromises()
    expect(rows[0].find('.diff-qty').text()).toContain('2.000')
    expect(rows[0].find('.diff-tag').text()).toContain('盘盈')

    // 第 2 行：账面 5，输入实盘 3 → 差异 -2.000 盘亏
    const rowsAfter = wrapper.findAll('.check-row')
    const input1 = rowsAfter[1].find('.actual-input input')
    await input1.setValue('3')
    await input1.trigger('input')
    await input1.trigger('change')
    await flushPromises()
    expect(rowsAfter[1].find('.diff-qty').text()).toContain('-2.000')
    expect(rowsAfter[1].find('.diff-tag').text()).toContain('盘亏')
  })

  it('保存实盘：调用 putItems（saveCheckItems）提交全部明细的实盘数量', async () => {
    const { wrapper } = await mountDetail()
    const rows = wrapper.findAll('.check-row')
    const input0 = rows[0].find('.actual-input input')
    await input0.setValue('8')
    await input0.trigger('change')
    await flushPromises()

    const saveBtn = wrapper.find('.save-check-btn')
    expect(saveBtn.exists()).toBe(true)
    await saveBtn.trigger('click')
    await flushPromises()
    expect(inventoryApi.saveCheckItems).toHaveBeenCalledWith(5, {
      items: expect.arrayContaining([
        expect.objectContaining({ id: 11, actualQty: 8 })
      ])
    })
  })

  it('审核：确认后调用 auditCheck 并刷新详情', async () => {
    const { wrapper } = await mountDetail()
    inventoryApi.auditCheck.mockClear()
    const auditBtn = wrapper.find('.audit-check-btn')
    expect(auditBtn.exists()).toBe(true)
    await auditBtn.trigger('click')
    await flushPromises()
    expect(inventoryApi.auditCheck).toHaveBeenCalledWith(5)
  })

  it('已审核的盘点单不显示保存与审核按钮', async () => {
    const { wrapper } = await mountDetail(makeDetail(1))
    expect(wrapper.find('.save-check-btn').exists()).toBe(false)
    expect(wrapper.find('.audit-check-btn').exists()).toBe(false)
  })
})
