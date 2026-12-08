/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// La SPA se publica en https://turnojusto.xkcx.cl desde la rama web del repositorio.
export default defineConfig({
  plugins: [react()],
  build: {
    outDir: 'dist',
    sourcemap: false,
    chunkSizeWarningLimit: 400,
    // Optimización S8: las bibliotecas van en archivos propios que cambian poco (el navegador los reutiliza
    // entre versiones de TurnoJusto) y cada pantalla en su propio archivo (React.lazy en App.tsx).
    rollupOptions: {
      output: {
        manualChunks(id: string) {
          if (!id.includes('node_modules')) return undefined
          if (id.includes('@azure/msal')) return 'msal'
          if (id.includes('@mui/icons-material')) return 'mui-iconos'
          if (id.includes('@mui') || id.includes('@emotion')) return 'mui'
          if (id.includes('@tanstack')) return 'react-query'
          if (/node_modules\/(react|react-dom|react-router|react-router-dom|scheduler)\//.test(id)) return 'react'
          return 'vendor'
        },
      },
    },
  },
  test: { environment: 'jsdom', globals: true, setupFiles: ['./src/setupTests.ts'], include: ['src/**/*.test.{ts,tsx}'] },
})
