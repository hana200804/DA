import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ mode }) => {
  const target = loadEnv(mode, '.', '').SIGNA_TARGET || 'http://localhost:8080';
  return {
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/icons/': {
          target,
          changeOrigin: true,
        },
        '/api/v1': {
          target,
          changeOrigin: true,
        },
      },
    },
  };
});
