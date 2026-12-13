import { defineConfig } from '@playwright/test'

const port = Number(process.env.FINTRACK_WEB_PORT ?? 4173)
const url = 'http://127.0.0.1:' + port

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  timeout: 45_000,
  use: { baseURL: url, trace: 'retain-on-failure' },
  webServer: {
    command: 'npm run preview -- --port ' + port,
    url,
    reuseExistingServer: false,
    timeout: 20_000,
  },
})
