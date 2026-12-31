import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // The API has no CORS headers and binds to loopback, so the browser reaches it through the dev server.
    proxy: { '/api': process.env.API_URL ?? 'http://127.0.0.1:8080' },
  },
});
