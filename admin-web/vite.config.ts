import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vitejs.dev/config/
export default defineConfig({
  // D20：管理端挂在同域 /admin 路径
  base: '/admin/',
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5174,
    proxy: {
      // 后端 API（开发环境）
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      // MinIO 静态资源（开发环境；/files 前缀仅用于区分，转发时去掉）
      '/files': {
        target: 'http://192.168.126.130:9000',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/files/, ''),
      },
    },
  },
})
