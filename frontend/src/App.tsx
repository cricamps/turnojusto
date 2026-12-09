import { Box, CircularProgress } from '@mui/material'
import { AuthenticatedTemplate, UnauthenticatedTemplate, useIsAuthenticated } from '@azure/msal-react'
import { lazy, Suspense, type ComponentType } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { ErrorApi } from './api/cliente'
import { usePerfil } from './api/hooks'
import { Layout } from './componentes/Layout'
import { Login } from './paginas/Login'
import { SinAcceso } from './paginas/SinAcceso'

// Optimización S8: cada pantalla se descarga recién cuando se abre (code splitting). La carga inicial
// solo trae el inicio de sesión, el marco y la pantalla de entrada del rol.
const pagina = <T,>(cargar: () => Promise<T>, nombre: keyof T) =>
  lazy(() => cargar().then((m) => ({ default: m[nombre] as ComponentType<any> })))
const Calendario = pagina(() => import('./paginas/Calendario'), 'Calendario')
const EmpleadoDetalle = pagina(() => import('./paginas/EmpleadoDetalle'), 'EmpleadoDetalle')
const Empleados = pagina(() => import('./paginas/Empleados'), 'Empleados')
const Empresa = pagina(() => import('./paginas/Empresa'), 'Empresa')
const Equipos = pagina(() => import('./paginas/Equipos'), 'Equipos')
const Feriados = pagina(() => import('./paginas/Feriados'), 'Feriados')
const Inicio = pagina(() => import('./paginas/Inicio'), 'Inicio')
const MiDisponibilidad = pagina(() => import('./paginas/MiDisponibilidad'), 'MiDisponibilidad')
const MisTurnos = pagina(() => import('./paginas/MisTurnos'), 'MisTurnos')
const Reemplazos = pagina(() => import('./paginas/Reemplazos'), 'Reemplazos')
const Reportes = pagina(() => import('./paginas/Reportes'), 'Reportes')
const Turnos = pagina(() => import('./paginas/Turnos'), 'Turnos')

const Cargando = () => <Box sx={{ display: 'grid', placeItems: 'center', minHeight: '50vh' }}><CircularProgress /></Box>

function AppAutenticada() {
  const autenticado = useIsAuthenticated()
  const { data: perfil, error, isLoading } = usePerfil(autenticado)
  if (isLoading || (!perfil && !error)) {
    return <Box sx={{ display: 'grid', placeItems: 'center', minHeight: '100vh' }}><CircularProgress /></Box>
  }
  if (error || !perfil) {
    const mensaje = error instanceof ErrorApi && error.estado === 403 ? error.message
      : `No se pudo cargar tu perfil: ${error?.message ?? 'error desconocido'}`
    return <SinAcceso mensaje={mensaje} />
  }
  const esEmpleado = perfil.rol === 'EMPLEADO'
  return (
    <Suspense fallback={<Cargando />}>
    <Routes>
      <Route element={<Layout perfil={perfil} />}>
        <Route index element={esEmpleado ? <Navigate to="/mis-turnos" replace /> : <Inicio perfil={perfil} />} />
        <Route path="mi-ficha" element={<EmpleadoDetalle perfil={perfil} idPropio={perfil.empleadoId} />} />
        {perfil.rol === 'ADMINISTRADOR' && <Route path="empresa" element={<Empresa />} />}
        {!esEmpleado && <Route path="equipos" element={<Equipos perfil={perfil} />} />}
        {!esEmpleado && <Route path="empleados" element={<Empleados perfil={perfil} />} />}
        {!esEmpleado && <Route path="empleados/:id" element={<EmpleadoDetalle perfil={perfil} />} />}
        {!esEmpleado && <Route path="turnos" element={<Turnos perfil={perfil} />} />}
        {!esEmpleado && <Route path="calendario" element={<Calendario perfil={perfil} />} />}
        <Route path="feriados" element={<Feriados perfil={perfil} />} />
        <Route path="mis-turnos" element={<MisTurnos />} />
        <Route path="disponibilidad" element={<MiDisponibilidad perfil={perfil} />} />
        <Route path="reemplazos" element={<Reemplazos perfil={perfil} />} />
        {!esEmpleado && <Route path="reportes" element={<Reportes perfil={perfil} />} />}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
    </Suspense>
  )
}

export default function App() {
  return (
    <>
      <AuthenticatedTemplate><AppAutenticada /></AuthenticatedTemplate>
      <UnauthenticatedTemplate><Login /></UnauthenticatedTemplate>
    </>
  )
}
