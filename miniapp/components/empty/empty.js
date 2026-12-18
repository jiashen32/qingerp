/**
 * empty 空状态组件：图标文字 + 可选操作按钮。
 */
Component({
  properties: {
    /** 主文案 */
    text: { type: String, value: '暂无数据' },
    /** 副文案 */
    tip: { type: String, value: '' },
    /** 操作按钮文字（为空不显示按钮） */
    actionText: { type: String, value: '' }
  },
  methods: {
    /** 点击操作按钮 */
    onAction() {
      this.triggerEvent('action')
    }
  }
})
