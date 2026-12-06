import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Dev proxy: the browser calls /api/... on this dev server (same origin, so no CORS),
    // and Vite forwards it to the API gateway.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
