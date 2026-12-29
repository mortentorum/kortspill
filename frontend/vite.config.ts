import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    fs: { allow: ['.', '../docs/spilleregler'] },
    proxy: { '/api': { target: 'http://localhost:8091', ws: true } },
  },
});
