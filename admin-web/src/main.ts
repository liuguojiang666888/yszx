import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import vPermission from './directives/permission'
import './styles/variables.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)
// Element Plus 全量引入 + 中文 locale
app.use(ElementPlus, { locale: zhCn })

app.directive('permission', vPermission)

app.mount('#app')
