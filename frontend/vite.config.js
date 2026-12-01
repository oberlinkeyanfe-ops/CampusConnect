import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api/auth': {
        target: process.env.AUTH_API_URL || 'http://localhost:8081',
        changeOrigin: true
      },
      '/api': {
        target: process.env.API_URL || 'http://localhost:8082',
        changeOrigin: true
      }
    }
  }
});
