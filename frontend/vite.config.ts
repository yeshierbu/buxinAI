import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const aiProxy = {
  '/ai': {
    target: 'http://localhost:8080',
    changeOrigin: true,
  },
} as const

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: { ...aiProxy },
  },
  // npm run preview 默认不带 dev 的 proxy，会导致 /ai 打不到后端 → Failed to fetch
  preview: {
    proxy: { ...aiProxy },
  },
})
