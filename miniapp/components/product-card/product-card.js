/**
 * product-card 商品库存卡片：商品名、规格、库存数量、均价、预警标记。
 * 用法：<product-card item="{{item}}" bindtap="onTap" />
 */
var logic = require('../../utils/logic')

Component({
  properties: {
    /** 库存行：{productId, productName, spec, unit, quantity, avgCost, warnType} */
    item: { type: Object, value: {} }
  },
  observers: {
    /** 格式化展示字段 */
    item(item) {
      var it = item || {}
      var warnType = it.warnType || 'normal'
      this.setData({
        qtyText: logic.formatQty(it.quantity),
        avgCostText: logic.formatPrice(it.avgCost),
        warnText: warnType === 'low' ? '缺货' : warnType === 'high' ? '积压' : '',
        warnClass: warnType === 'low' ? 'tag-danger' : 'tag-warning'
      })
    }
  },
  data: {
    qtyText: '—',
    avgCostText: '—',
    warnText: '',
    warnClass: ''
  },
  methods: {
    /** 点击卡片 */
    onTap() {
      this.triggerEvent('tap', { item: this.properties.item })
    }
  }
})
