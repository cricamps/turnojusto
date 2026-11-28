import { Box, CircularProgress } from '@mui/material'
import { AuthenticatedTemplate, UnauthenticatedTemplate, useIsAuthenticated } from '@azure/msal-react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { ErrorApi } from './api/cliente'
import { usePerfil } from './api/hooks'
import { Layout } from './componentes/Layout'
import { EmpleadoDetalle } from './paginas/EmpleadoDetalle'
import { Empleados } from './paginas/Empleados'
import { Empresa } from './paginas/Empresa'
import { Equipos } from './paginas/Equipos'
import { Inicio } from './paginas/Inicio'
import { Calendario } from './paginas/Calendario'
import { Feriados } from './paginas/Feriados'
import { Login } from './paginas/Login'
import { MiDisponibilidad } from './paginas/MiDisponibilidad'
import { MisTurnos } from './paginas/MisTurnos'
import { Reemplazos } from './paginas/Reemplazos'
import { Reportes } from './paginas/Reportes'
import { Turnos } from './paginas/Turnos'
import { SinAcceso } from './paginas/SinAcceso'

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
