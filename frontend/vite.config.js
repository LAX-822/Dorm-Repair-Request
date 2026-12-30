/**
 * 【代码分类】前端界面与交互实现（工程构建配置）—— 成员 4 负责
 * 【核心功能】Vite 6 构建配置、@ 路径别名及开发环境 /api 反向代理转发至 Spring Boot 后端。
 */
import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const proxyTarget = env.VITE_API_PROXY_TARGET || 'http://127.0.0.1:8080'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      proxy: {
        // 开发环境下 /api 请求统一转发到 Spring Boot，浏览器无需处理跨域
        '/api': {
          target: proxyTarget,
          changeOrigin: true,
        },
      },
    },
    preview: {
      host: '127.0.0.1',
      port: 4173,
    },
    build: {
      // Element Plus 采用整包引入，基础版单个依赖块约 1.1 MB；后续可按需引入进一步拆分
      chunkSizeWarningLimit: 1300,
    },
  }
})
