/**
 * 轻舟进销存 LightERP 小程序入口。
 * 全局只保存少量状态；登录态、用户信息统一由 utils/auth.js 读写本地缓存。
 */
import { getToken } from './utils/auth'

App({
  globalData: {
    /** 后端接口基地址（开发者工具不校验合法域名） */
    baseUrl: 'http://localhost:8080/api'
  },
  onLaunch() {
    // 记录启动时间，便于排查；token 失效由 request.js 统一 401 处理
    this.globalData.launchAt = Date.now()
    if (!getToken()) {
      this.globalData.launchAt = Date.now()
    }
  }
})
