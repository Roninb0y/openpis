import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173
  },
  build: {
    chunkSizeWarningLimit: 900,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('echarts') || id.includes('zrender')) return 'echarts'
            if (id.includes('konva') || id.includes('vue-konva')) return 'konva'
            if (id.includes('element-plus') || id.includes('@element-plus')) return 'element-plus'
            if (
              id.includes('/vue/') ||
              id.includes('\\vue\\') ||
              id.includes('vue-router') ||
              id.includes('pinia') ||
              id.includes('axios')
            ) {
              return 'vue-vendor'
            }
          }
        }
      }
    }
  }
})
