import { defineConfig, devices } from '@playwright/test'

/**
 * Pruebas de interfaz (Playwright). Corren contra el servidor de desarrollo de Vite y los arneses
 * de e2e/, sin Entra ni la API, para ejecutarse en cada push del pipeline.
 * PW_CHROME=1 usa el Google Chrome instalado en vez del Chromium de Playwright.
 */
export default defineConfig({
  testDir: 'e2e',
  outputDir: 'e2e/resultados/artefactos',
  reporter: [['list'], ['html', { outputFolder: 'e2e/resultados/reporte', open: 'never' }]],
  use: { baseURL: 'http://localhost:4173', trace: 'retain-on-failure' },
  projects: [{ name: 'android-360', use: { ...devices['Pixel 5'], ...(process.env.PW_CHROME ? { channel: 'chrome' } : {}) } }],
  webServer: { command: 'npx vite --port 4173 --strictPort', url: 'http://localhost:4173/e2e/mis-turnos.html', reuseExistingServer: true, timeout: 60_000 },
})
