import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      // 后端 API（Spring Boot）
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      // MinIO 文件直链（去掉 /files 前缀后转发）
      '/files': {
        target: 'http://192.168.126.130:9000',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/files/, ''),
      },
    },
  },
})
