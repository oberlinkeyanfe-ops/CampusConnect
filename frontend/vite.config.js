import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// En developpement, /api est relaye vers le Service Etudiant (ou la Gateway de l'equipe via API_URL).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api': process.env.API_URL || 'http://localhost:8082'
    }
  }
});
