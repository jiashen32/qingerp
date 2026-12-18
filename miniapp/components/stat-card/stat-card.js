/**
 * stat-card 指标卡组件：标题 + 数值 + 可选副标题。
 * 用法：<stat-card label="今日销售额" value="1,234.00" tone="primary" />
 */
Component({
  properties: {
    /** 指标名称 */
    label: { type: String, value: '' },
    /** 指标数值（已格式化） */
    value: { type: String, value: '—' },
    /** 副标题/说明 */
    hint: { type: String, value: '' },
    /** 色调：primary | danger | success | warning | default */
    tone: { type: String, value: 'default' }
  },
  methods: {
    /** 点击卡片触发 tap 事件 */
    onTap() {
      this.triggerEvent('tap')
    }
  }
})
