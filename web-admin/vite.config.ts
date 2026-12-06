import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', '');
  const dataMode = env.VITE_DATA_MODE ?? 'api';
  if (dataMode !== 'api' && dataMode !== 'demo') {
    throw new Error('VITE_DATA_MODE chỉ nhận api hoặc demo.');
  }
  const target = env.SIGNA_TARGET || 'http://localhost:8080';
  return {
    build: {
      // MapLibre được tải riêng khi bản đồ xuất hiện và có kích thước khoảng 1,12 MB.
      chunkSizeWarningLimit: 1150,
    },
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
