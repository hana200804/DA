import { defineConfig } from '@playwright/test';

const origin = 'http://127.0.0.1:5183';

export default defineConfig({
  testDir: 'tests/e2e',
  use: { baseURL: origin, browserName: 'chromium' },
  webServer: {
    command: 'npm run dev -- --port 5183',
    url: origin,
    env: { VITE_DATA_MODE: 'api', VITE_API_CONTRACT: 'signa' },
  },
});
