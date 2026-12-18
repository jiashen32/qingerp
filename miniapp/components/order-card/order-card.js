/**
 * order-card 单据卡片：类型、单号、往来单位、金额、状态标签、时间。
 * 用法：<order-card item="{{item}}" bindtap="onTap" />
 */
var logic = require('../../utils/logic')

/** 状态标签文案与样式 */
var STATUS_MAP = {
  purchase: { 0: ['草稿', 'tag-info'], 1: ['已入库', 'tag-success'], 2: ['已作废', 'tag-danger'] },
  sales: { 0: ['草稿', 'tag-info'], 1: ['已出库', 'tag-success'], 2: ['已作废', 'tag-danger'] },
  stock: { 0: ['草稿', 'tag-info'], 1: ['已审核', 'tag-success'], 2: ['已作废', 'tag-danger'] }
}

Component({
  properties: {
    /** 单据行：{type, id, no, partnerName, amount, status, statusName, createTime, bizGroup} */
    item: { type: Object, value: {} }
  },
  observers: {
    /** 计算展示文案 */
    item(item) {
      var it = item || {}
      var group = it.bizGroup || (it.type === 'sales' ? 'sales' : it.type === 'purchase' ? 'purchase' : 'stock')
      var typeText = it.typeName || (group === 'sales' ? '销售出库' : group === 'purchase' ? '采购入库' : '库存单据')
      var map = STATUS_MAP[group] || STATUS_MAP.stock
      var st = map[it.status] || ['', 'tag-info']
      this.setData({
        typeText: typeText,
        statusText: st[0],
        statusClass: st[1],
        amountText: logic.formatMoney(it.amount),
        timeText: logic.formatDate(it.createTime)
      })
    }
  },
  data: {
    typeText: '单据',
    statusText: '',
    statusClass: 'tag-info',
    amountText: '—',
    timeText: '—'
  },
  methods: {
    /** 点击卡片 */
    onTap() {
      this.triggerEvent('tap', { item: this.properties.item })
    }
  }
})
