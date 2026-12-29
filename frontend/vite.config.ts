import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  // Where "npm run dev" sends /api: the app started with ./mvnw. Not prefixed with VITE_: it never goes to the bundle
  const env = loadEnv(mode, process.cwd(), 'API_')
  const target = env.API_PROXY_TARGET || 'http://localhost:8080'

  return {
    plugins: [react()],
    // Never inline an asset as a "data:" URL: the Content-Security-Policy of nginx would block it
    build: { assetsInlineLimit: 0 },
    server: {
      // Same as nginx: only /api/... reaches the app, without the prefix
      proxy: { '^/api/': { target, rewrite: (path) => path.replace(/^\/api/, '') } },
    },
  }
})
