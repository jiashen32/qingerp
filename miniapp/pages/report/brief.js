/**
 * 经营简报页（老板/管理员）：
 * - 加载 /mini/report/brief
 * - 指标卡：今日销售、今日采购、本月销售、本月采购、本月毛利、库存总值、库存预警、应收余额、应付余额
 * - 7 日销售柱状图（mini-chart Canvas 2D）
 * - 销售 Top3 列表
 */
var request = require('../../utils/request')
var logic = require('../../utils/logic')

Page({
  data: {
    loading: true,
    cards: [],
    weekTrend: [],
    topProducts: [],
    topTotal: 0
  },

  onLoad() {
    this.loadBrief()
  },

  onPullDownRefresh() {
    this.loadBrief().then(function () {
      wx.stopPullDownRefresh()
    })
  },

  /** 加载经营简报 */
  loadBrief() {
    var that = this
    this.setData({ loading: true })
    return request
      .get('/mini/report/brief')
      .then(function (data) {
        var d = data || {}
        var warningCount = Number(d.warningCount) || 0
        var cards = [
          { key: 'todaySales', label: '今日销售额', value: logic.formatMoney(d.todaySales), tone: 'primary' },
          { key: 'todayPurchase', label: '今日采购额', value: logic.formatMoney(d.todayPurchase), tone: 'default' },
          { key: 'monthSales', label: '本月销售额', value: logic.formatMoney(d.monthSales), tone: 'primary' },
          { key: 'monthPurchase', label: '本月采购额', value: logic.formatMoney(d.monthPurchase), tone: 'default' },
          { key: 'monthProfit', label: '本月毛利', value: logic.formatMoney(d.monthProfit), tone: Number(d.monthProfit) < 0 ? 'danger' : 'primary' },
          { key: 'stockValue', label: '库存总值', value: logic.formatMoney(d.stockValue), tone: 'default' },
          { key: 'warningCount', label: '库存预警', value: warningCount + ' 项', tone: warningCount > 0 ? 'danger' : 'success' },
          { key: 'receivableTotal', label: '应收余额', value: logic.formatMoney(d.receivableTotal), tone: 'default' },
          { key: 'payableTotal', label: '应付余额', value: logic.formatMoney(d.payableTotal), tone: 'default' }
        ]
        var tops = (d.topProducts || []).map(function (p, i) {
          var out = {}
          for (var k in p) out[k] = p[k]
          out.rank = i + 1
          out.qtyText = logic.formatQty(p.qty)
          out.amountText = logic.formatMoney(p.amount)
          return out
        })
        that.setData({
          cards: cards,
          weekTrend: logic.buildTrendData(d.weekTrend || []),
          topProducts: tops,
          topTotal: tops.reduce(function (s, p) {
            return s + (Number(p.amount) || 0)
          }, 0),
          loading: false
        })
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /** 返回 */
  goBack() {
    wx.navigateBack()
  }
})
