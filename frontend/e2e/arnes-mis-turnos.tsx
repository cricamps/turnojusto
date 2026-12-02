/**
 * Arnés de prueba de interfaz (caja gris): monta la página real Mis turnos con el tema de la
 * aplicación y datos de QA ya cargados en la caché, sin Microsoft Entra ni la API. Lo usa
 * Playwright para verificar CP-11 en un celular de 360 × 800 px. No forma parte del build.
 */
import { CssBaseline, ThemeProvider } from '@mui/material'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createRoot } from 'react-dom/client'
import { MemoryRouter } from 'react-router-dom'
import type { MiTurno } from '../src/api/tipos'
import { MisTurnos } from '../src/paginas/MisTurnos'
import { tema } from '../src/tema'

const turno = (id: number, fecha: string, extra: Partial<MiTurno> = {}): MiTurno => ({
  asignacionId: id, fecha, turno: 'Sábado mañana', horaInicio: '09:00', horaFin: '14:00', equipoId: 2001,
  sucursalId: 1001, estado: 'ASIGNADO', cubroUnReemplazo: false, ...extra,
})

// Valentina Rojas (emp.qa1), diciembre de 2026: 4 turnos publicados (CP-11).
const turnos: MiTurno[] = [
  turno(1, '2026-12-05'),
  turno(2, '2026-12-11', { turno: 'Viernes tarde con un nombre largo para probar el ajuste', horaInicio: '17:00', horaFin: '21:00' }),
  turno(3, '2026-12-19', { estado: 'REEMPLAZADO' }),
  turno(4, '2026-12-26', { estado: 'REEMPLAZADO', cubroUnReemplazo: true }),
]

const consultas = new QueryClient({ defaultOptions: { queries: { staleTime: Infinity, retry: false } } })
consultas.setQueryData(['mis-turnos', 2026, 12], turnos)

createRoot(document.getElementById('root')!).render(
  <QueryClientProvider client={consultas}>
    <ThemeProvider theme={tema}>
      <CssBaseline />
      <MemoryRouter><div style={{ padding: 16 }}><MisTurnos /></div></MemoryRouter>
    </ThemeProvider>
  </QueryClientProvider>,
)
