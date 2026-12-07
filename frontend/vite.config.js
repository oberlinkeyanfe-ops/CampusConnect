import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api/courses': {
        target: process.env.COURSE_API_URL || 'http://localhost:8085',
        changeOrigin: true
      },
      '/api/enrollments': {
        target: process.env.ENROLLMENT_API_URL || 'http://localhost:8086',
        changeOrigin: true
      },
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
