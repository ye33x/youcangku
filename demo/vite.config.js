import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

// 后端地址可通过环境变量覆盖：VITE_API_TARGET=http://127.0.0.1:8080
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_API_TARGET || 'http://127.0.0.1:8080'

  return {
    plugins: [vue()],
    base: './',
    server: {
      port: 5175,
      host: '127.0.0.1',
      strictPort: true,
      // 开发期用代理转发 /api，浏览器同源，不存在跨域问题
      proxy: {
        '/api': {
          target,
          changeOrigin: true
        }
      },
      watch: {
        // 编辑器保存时会在 src 下产生临时目录，Vite 的文件监听会因 EBUSY 崩溃，直接忽略
        ignored: ['**/*.tmpdir/**', '**/.*.tmp*', '**/dist/**', '**/.tmp/**']
      }
    }
  }
})
