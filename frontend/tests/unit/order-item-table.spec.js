import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { defineComponent, h, ref } from 'vue'
import ElementPlus from 'element-plus'
import OrderItemTable from '@/components/OrderItemTable.vue'

// mock 商品选择器依赖的接口，让 ProductSelect 挂载时返回固定商品选项
vi.mock('@/api/basic', () => ({
  productOptions: vi.fn(() => Promise.resolve([
    { id: 1, skuNo: 'SKU001', name: '可口可乐', spec: '500ml', unit: '瓶', purchasePrice: 2.5, salePrice: 3.5 },
    { id: 2, skuNo: 'SKU002', name: '乐事薯片', spec: '70g', unit: '袋', purchasePrice: 4, salePrice: 6 }
  ]))
}))

/** 用宿主组件承载 v-model，便于测试双向绑定与合计计算 */
function mountTable(props = {}, initialRows = [{ productId: 1, qty: 2, price: 2.5, remark: '' }]) {
  const items = ref(initialRows.map((r) => ({ ...r })))
  const Host = defineComponent({
    setup() {
      return () => h(OrderItemTable, {
        ...props,
        mode: props.mode || 'purchase',
        modelValue: items.value,
        'onUpdate:modelValue': (v) => { items.value = v }
      })
    }
  })
  const wrapper = mount(Host, { global: { plugins: [ElementPlus] } })
  return { wrapper, items }
}

describe('components/OrderItemTable', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('行金额 = 数量 × 单价，并展示数量合计与金额合计', async () => {
    const { wrapper } = mountTable({ mode: 'purchase' }, [
      { productId: 1, qty: 2, price: 2.5, remark: '' },
      { productId: 2, qty: 3, price: 4.25, remark: '' }
    ])
    await flushPromises()
    const rows = wrapper.findAll('.item-row')
    expect(rows.length).toBe(2)
    // 第 1 行 2 × 2.5 = 5.00；第 2 行 3 × 4.25 = 12.75
    expect(rows[0].find('.row-amount').text()).toContain('5.00')
    expect(rows[1].find('.row-amount').text()).toContain('12.75')
    // 合计：数量 5.000，金额 17.75
    expect(wrapper.find('.total-qty').text()).toContain('5.000')
    expect(wrapper.find('.total-amount').text()).toContain('17.75')
  })

  it('修改数量后行金额与合计同步变化，并触发行金额精度两位四舍五入', async () => {
    const { wrapper, items } = mountTable({ mode: 'purchase' }, [
      { productId: 1, qty: 1, price: 2.5, remark: '' }
    ])
    await flushPromises()
    const qtyInput = wrapper.find('.item-row .qty-input input')
    await qtyInput.setValue('3')
    await qtyInput.trigger('input')
    await qtyInput.trigger('change')
    await flushPromises()
    expect(items.value[0].qty).toBe(3)
    expect(wrapper.find('.row-amount').text()).toContain('7.50')

    // 3 × 0.3333 = 0.9999 → 四舍五入保留 2 位 = 1.00
    const priceInput = wrapper.find('.item-row .price-input input')
    await priceInput.setValue('0.3333')
    await priceInput.trigger('input')
    await priceInput.trigger('change')
    await flushPromises()
    expect(items.value[0].price).toBeCloseTo(0.3333, 4)
    expect(wrapper.find('.row-amount').text()).toContain('1.00')
  })

  it('数量输入精度为 3 位小数：输入 2.1236 后落为 2.124', async () => {
    const { wrapper, items } = mountTable({ mode: 'purchase' }, [
      { productId: 1, qty: 1, price: 10, remark: '' }
    ])
    await flushPromises()
    const qtyInput = wrapper.find('.item-row .qty-input input')
    await qtyInput.setValue('2.1236')
    await qtyInput.trigger('change')
    await flushPromises()
    expect(items.value[0].qty).toBeCloseTo(2.124, 3)
  })

  it('新增明细行与删除明细行：删除最后一行时保底保留一行空行', async () => {
    const { wrapper, items } = mountTable({ mode: 'purchase' }, [
      { productId: 1, qty: 2, price: 2.5, remark: '' },
      { productId: 2, qty: 1, price: 4, remark: '' }
    ])
    await flushPromises()

    await wrapper.find('.add-row-btn').trigger('click')
    await flushPromises()
    expect(items.value.length).toBe(3)
    expect(wrapper.findAll('.item-row').length).toBe(3)

    // 删除前两行 → 剩 1 行
    await wrapper.findAll('.remove-row-btn')[0].trigger('click')
    await flushPromises()
    expect(items.value.length).toBe(2)
    await wrapper.findAll('.remove-row-btn')[0].trigger('click')
    await flushPromises()
    expect(items.value.length).toBe(1)

    // 再删最后一行 → 仍保留 1 行空行
    await wrapper.findAll('.remove-row-btn')[0].trigger('click')
    await flushPromises()
    expect(items.value.length).toBe(1)
    expect(items.value[0].productId).toBeNull()
    expect(items.value[0].qty).toBeNull()
  })

  it('调拨模式不显示单价/金额列，仅保留数量与合计数量', async () => {
    const { wrapper } = mountTable({ mode: 'transfer' }, [
      { productId: 1, qty: 5 }
    ])
    await flushPromises()
    expect(wrapper.find('.item-row .price-input').exists()).toBe(false)
    expect(wrapper.find('.item-row .row-amount').exists()).toBe(false)
    expect(wrapper.find('.total-qty').text()).toContain('5.000')
  })
})
