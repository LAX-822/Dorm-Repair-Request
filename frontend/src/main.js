/**
 * 【代码分类】前端界面与交互实现（应用启动入口）—— 成员 4 负责
 * 【核心功能】初始化 Vue 3 实例，注册 Pinia、Vue Router 与 Element Plus 中文语言包并挂载至页面。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import './styles/main.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

app.mount('#app')
