/**
 * mini-chart 轻量图表组件（Canvas 2D，无第三方依赖）。
 * 支持 bar 柱状图 / line 折线图，用于 7 日销售趋势等小图。
 * 数据格式：[{label: '12-13', value: 100}, ...]
 */
var logic = require('../../utils/logic')

Component({
  properties: {
    /** 图表数据 */
    data: { type: Array, value: [] },
    /** 图表类型：bar | line */
    type: { type: String, value: 'bar' },
    /** 画布高度（rpx） */
    height: { type: Number, value: 320 }
  },
  data: {
    canvasId: 'mini-chart'
  },
  observers: {
    /** 数据变化后重绘（组件挂载后 canvasReady 为 true 才绘制） */
    data() {
      if (this._ready) this.draw()
    },
    type() {
      if (this._ready) this.draw()
    }
  },
  lifetimes: {
    ready() {
      this._ready = true
      this.draw()
    }
  },
  methods: {
    /** 获取 canvas 节点并绘制 */
    draw() {
      var that = this
      this.createSelectorQuery()
        .select('#mini-chart')
        .fields({ node: true, size: true })
        .exec(function (res) {
          var info = res && res[0]
          if (!info || !info.node) return
          var canvas = info.node
          var ctx = canvas.getContext('2d')
          var dpr = 2
          try {
            var sys = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync()
            dpr = sys.pixelRatio || 2
          } catch (e) {
            dpr = 2
          }
          var width = info.width || 300
          var height = info.height || 150
          canvas.width = width * dpr
          canvas.height = height * dpr
          ctx.scale(dpr, dpr)
          ctx.clearRect(0, 0, width, height)
          that.paint(ctx, width, height, that.properties.data || [], that.properties.type)
        })
    },

    /**
     * 绘制柱状图/折线图。
     * @param {Object} ctx Canvas 2D 上下文
     * @param {number} width 画布宽度（CSS 像素）
     * @param {number} height 画布高度（CSS 像素）
     * @param {Array<{label: string, value: number}>} list 图表数据
     * @param {string} type 图表类型
     */
    paint(ctx, width, height, list, type) {
      var padTop = 24
      var padBottom = 28
      var padLeft = 8
      var padRight = 8
      var chartW = Math.max(10, width - padLeft - padRight)
      var chartH = Math.max(10, height - padTop - padBottom)
      var baseY = padTop + chartH

      // 基线
      ctx.strokeStyle = '#e5e7eb'
      ctx.lineWidth = 1
      ctx.beginPath()
      ctx.moveTo(padLeft, baseY)
      ctx.lineTo(padLeft + chartW, baseY)
      ctx.stroke()

      if (!list.length) {
        ctx.fillStyle = '#9ca3af'
        ctx.font = '12px sans-serif'
        ctx.textAlign = 'center'
        ctx.fillText('暂无数据', width / 2, height / 2)
        return
      }

      var maxVal = 0
      for (var i = 0; i < list.length; i++) {
        var v = Number(list[i] && list[i].value) || 0
        if (v > maxVal) maxVal = v
      }
      if (maxVal <= 0) maxVal = 1

      var n = list.length
      var slot = chartW / n
      var barW = Math.min(28, Math.max(6, slot * 0.5))

      if (type === 'line') {
        // 折线图
        ctx.strokeStyle = '#0f766e'
        ctx.fillStyle = '#0f766e'
        ctx.lineWidth = 2
        ctx.beginPath()
        for (var j = 0; j < n; j++) {
          var val = Number(list[j] && list[j].value) || 0
          var x = padLeft + slot * j + slot / 2
          var y = baseY - (val / maxVal) * chartH
          if (j === 0) ctx.moveTo(x, y)
          else ctx.lineTo(x, y)
        }
        ctx.stroke()
        for (var k = 0; k < n; k++) {
          var val2 = Number(list[k] && list[k].value) || 0
          var x2 = padLeft + slot * k + slot / 2
          var y2 = baseY - (val2 / maxVal) * chartH
          ctx.beginPath()
          ctx.arc(x2, y2, 3, 0, Math.PI * 2)
          ctx.fill()
        }
      } else {
        // 柱状图
        for (var m = 0; m < n; m++) {
          var val3 = Number(list[m] && list[m].value) || 0
          var barH = (val3 / maxVal) * chartH
          var bx = padLeft + slot * m + (slot - barW) / 2
          var by = baseY - barH
          ctx.fillStyle = '#0f766e'
          ctx.beginPath()
          // 顶部圆角矩形
          var r = Math.min(4, barW / 2, barH / 2)
          ctx.moveTo(bx, baseY)
          ctx.lineTo(bx, by + r)
          ctx.quadraticCurveTo(bx, by, bx + r, by)
          ctx.lineTo(bx + barW - r, by)
          ctx.quadraticCurveTo(bx + barW, by, bx + barW, by + r)
          ctx.lineTo(bx + barW, baseY)
          ctx.closePath()
          ctx.fill()
          // 柱顶数值（仅大值显示，避免拥挤）
          if (val3 > 0 && n <= 10) {
            ctx.fillStyle = '#6b7280'
            ctx.font = '10px sans-serif'
            ctx.textAlign = 'center'
            ctx.fillText(String(Math.round(val3 * 100) / 100), bx + barW / 2, by - 4)
          }
        }
      }

      // X 轴标签
      ctx.fillStyle = '#9ca3af'
      ctx.font = '10px sans-serif'
      ctx.textAlign = 'center'
      var step = n > 7 ? Math.ceil(n / 7) : 1
      for (var p = 0; p < n; p += step) {
        var label = (list[p] && list[p].label) || ''
        var lx = padLeft + slot * p + slot / 2
        ctx.fillText(String(label), lx, baseY + 16)
      }
    },

    /** 对外暴露：把原始 7 日趋势数据转为图表数据并绘制 */
    setTrend(list) {
      var data = logic.buildTrendData(list || [])
      this.setData({ data: data })
    }
  }
})
