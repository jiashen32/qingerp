import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus, { ElMessageBox } from 'element-plus'

// 模拟基础资料接口
vi.mock('@/api/basic', () => ({
  getCategoryTree: vi.fn(() => Promise.resolve([])),
  pageProducts: vi.fn(),
  productOptions: vi.fn(() => Promise.resolve([])),
  getProductByBarcode: vi.fn(),
  getProduct: vi.fn(),
  createProduct: vi.fn(() => Promise.resolve(1)),
  updateProduct: vi.fn(() => Promise.resolve()),
  deleteProduct: vi.fn(() => Promise.resolve()),
  changeProductStatus: vi.fn(() => Promise.resolve()),
  importProducts: vi.fn(),
  exportProducts: vi.fn(),
  uploadFile: vi.fn()
}))

// 覆盖 message-box 的 confirm 为可控 mock
vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessageBox: {
      ...actual.ElMessageBox,
      confirm: vi.fn(() => Promise.resolve('confirm')),
      alert: vi.fn(() => Promise.resolve())
    },
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as basicApi from '@/api/basic'
import ProductPage from '@/views/basic/product/index.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

const PRODUCTS = [
  {
    id: 1, skuNo: 'SKU001', name: '可口可乐 500ml', categoryId: 1, categoryName: '饮料酒水',
    spec: '500ml', unit: '瓶', barcode: '6900000000001', purchasePrice: 2.5, salePrice: 3.5,
    minStock: 10, maxStock: 100, status: 1, image: '', remark: ''
  },
  {
    id: 2, skuNo: 'SKU002', name: '乐事薯片', categoryId: 2, categoryName: '休闲零食',
    spec: '70g', unit: '袋', barcode: '6900000000002', purchasePrice: 4, salePrice: 6,
    minStock: 5, maxStock: 50, status: 0, image: '', remark: ''
  }
]

/** 挂载商品管理页（ADMIN 角色拥有全部权限） */
async function mountPage() {
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = ['ADMIN']
  const wrapper = mount(ProductPage, { global: { plugins: [pinia, ElementPlus], directives: { hasPerm } } })
  await flushPromises()
  return wrapper
}

describe('views/basic/product', () => {
  beforeEach(() => {
    basicApi.pageProducts.mockReset()
    basicApi.pageProducts.mockResolvedValue({ list: PRODUCTS, total: 2, pageNum: 1, pageSize: 10 })
    basicApi.deleteProduct.mockClear()
    ElMessageBox.confirm.mockClear()
  })

  it('挂载后加载商品列表并渲染商品名与条码', async () => {
    const wrapper = await mountPage()
    expect(basicApi.pageProducts).toHaveBeenCalled()
    expect(wrapper.text()).toContain('可口可乐 500ml')
    expect(wrapper.text()).toContain('乐事薯片')
    expect(wrapper.text()).toContain('6900000000001')
  })

  it('按关键字搜索时带 keyword 参数重新请求并回到第 1 页', async () => {
    const wrapper = await mountPage()
    basicApi.pageProducts.mockClear()
    const keywordInput = wrapper.find('input[placeholder="商品名称/编码/条码"]')
    await keywordInput.setValue('可乐')
    await wrapper.find('.search-btn').trigger('click')
    await flushPromises()
    expect(basicApi.pageProducts).toHaveBeenCalledWith(
      expect.objectContaining({ keyword: '可乐', pageNum: 1 })
    )
  })

  it('删除需确认后才调用删除接口并刷新列表', async () => {
    const wrapper = await mountPage()
    basicApi.pageProducts.mockClear()

    // 未确认（取消）时不得调用删除接口
    ElMessageBox.confirm.mockRejectedValueOnce('cancel')
    const firstDel = wrapper.findAll('.del-btn')[0]
    await firstDel.trigger('click')
    await flushPromises()
    expect(ElMessageBox.confirm).toHaveBeenCalled()
    expect(basicApi.deleteProduct).not.toHaveBeenCalled()

    // 确认后调用删除接口并刷新列表
    ElMessageBox.confirm.mockResolvedValueOnce('confirm')
    await firstDel.trigger('click')
    await flushPromises()
    expect(basicApi.deleteProduct).toHaveBeenCalledWith(1)
    expect(basicApi.pageProducts).toHaveBeenCalled()
  })
})
