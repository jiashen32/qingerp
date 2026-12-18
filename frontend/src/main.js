import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import 'nprogress/nprogress.css'

import App from './App.vue'
import router from './router'
import hasPerm from './directives/hasPerm'
import './assets/styles/variables.css'
import './assets/styles/index.css'

// 创建应用实例：Pinia → Router → Element Plus（中文）→ 权限指令
const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.directive('hasPerm', hasPerm)
app.mount('#app')
