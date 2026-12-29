import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Bygg felleskomponentene uten å kreve en ferdig spillside.
export default defineConfig({
  plugins: [react()],
  build: {
    lib: { entry: 'src/index.ts', formats: ['es'], fileName: 'kortspill' },
    rolldownOptions: { external: ['react', 'react/jsx-runtime'] },
  },
});
