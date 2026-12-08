import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from './cliente'
import type {
  AsignacionCalendario, Calendario, CambioCalendario, ConfigTurno, ConfigTurnoForm, Empleado, EmpleadoForm, Empresa, Equipo, Feriado, MiTurno,
  Pagina, Perfil, PersonaDirectorio, Propuesta, Reemplazo, Region, ReporteEquidad, Restriccion, Sucursal, SucursalForm,
  TipoRestriccion, Traslado,
} from './tipos'

/** Consultas y mutaciones de la API con caché de TanStack Query. */
export const usePerfil = (habilitado: boolean) =>
  useQuery({ queryKey: ['perfil'], queryFn: () => api<Perfil>('/api/v1/empleados/me'), enabled: habilitado, retry: false })

export const useEmpresa = () => useQuery({ queryKey: ['empresa'], queryFn: () => api<Empresa>('/api/v1/empresa') })
export const useRegiones = () =>
  useQuery({ queryKey: ['regiones'], queryFn: () => api<Region[]>('/api/v1/regiones'), staleTime: Infinity })
export const useSucursales = () => useQuery({ queryKey: ['sucursales'], queryFn: () => api<Sucursal[]>('/api/v1/sucursales') })
export const useEquipos = () => useQuery({ queryKey: ['equipos'], queryFn: () => api<Equipo[]>('/api/v1/equipos') })
export const useResumenEmpleados = (habilitado = true) =>
  useQuery({
    queryKey: ['empleados', 'resumen'],
    queryFn: () => api<{ activos: number; inactivos: number }>('/api/v1/empleados/resumen'),
    enabled: habilitado,
  })

export interface FiltroEmpleados {
  q?: string
  sucursalId?: number | ''
  equipoId?: number | ''
  estado?: '' | 'ACTIVO' | 'INACTIVO'
  pagina?: number
  tamano?: number
}

export const useEmpleados = (f: FiltroEmpleados, habilitado = true) => {
  const p = new URLSearchParams()
  if (f.q && f.q.trim().length >= 2) p.set('q', f.q.trim())
  if (f.sucursalId) p.set('sucursalId', String(f.sucursalId))
  if (f.equipoId) p.set('equipoId', String(f.equipoId))
  if (f.estado) p.set('estado', f.estado)
  p.set('pagina', String(f.pagina ?? 0))
  p.set('tamano', String(f.tamano ?? 25))
  return useQuery({
    queryKey: ['empleados', p.toString()],
    queryFn: () => api<Pagina<Empleado>>(`/api/v1/empleados?${p}`),
    enabled: habilitado,
    placeholderData: (anterior) => anterior,
  })
}

export const useEmpleado = (id: number) =>
  useQuery({ queryKey: ['empleado', id], queryFn: () => api<Empleado>(`/api/v1/empleados/${id}`) })
export const useTraslados = (id: number) =>
  useQuery({ queryKey: ['empleado', id, 'traslados'], queryFn: () => api<Traslado[]>(`/api/v1/empleados/${id}/traslados`) })

/** Mutación que invalida las consultas indicadas al terminar bien. */
function useAccion<V, R>(fn: (v: V) => Promise<R>, invalidar: string[][]) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: () => invalidar.forEach((k) => qc.invalidateQueries({ queryKey: k })),
  })
}

export const useGuardarEmpresa = () =>
  useAccion((e: Pick<Empresa, 'razonSocial' | 'nombreFantasia' | 'correoContacto' | 'telefono'>) =>
    api<Empresa>('/api/v1/empresa', { metodo: 'PUT', cuerpo: e }), [['empresa']])

export const useGuardarSucursal = () =>
  useAccion(({ id, datos }: { id?: number; datos: SucursalForm }) =>
    api<Sucursal>(id ? `/api/v1/sucursales/${id}` : '/api/v1/sucursales', { metodo: id ? 'PUT' : 'POST', cuerpo: datos }),
  [['sucursales']])

export const useEstadoSucursal = () =>
  useAccion(({ id, activa }: { id: number; activa: boolean }) =>
    api<Sucursal>(`/api/v1/sucursales/${id}/${activa ? 'activar' : 'desactivar'}`, { metodo: 'POST' }), [['sucursales']])

export const useGuardarEquipo = () =>
  useAccion(({ id, datos }: { id?: number; datos: { sucursalId: number; nombre: string; descripcion: string } }) =>
    api<Equipo>(id ? `/api/v1/equipos/${id}` : '/api/v1/equipos', { metodo: id ? 'PUT' : 'POST', cuerpo: datos }),
  [['equipos'], ['sucursales']])

export const useEstadoEquipo = () =>
  useAccion(({ id, activo }: { id: number; activo: boolean }) =>
    api<Equipo>(`/api/v1/equipos/${id}/${activo ? 'activar' : 'desactivar'}`, { metodo: 'POST' }), [['equipos'], ['sucursales']])

export const useAsignarCoordinador = () =>
  useAccion(({ id, empleadoId }: { id: number; empleadoId: number }) =>
    api<Equipo>(`/api/v1/equipos/${id}/coordinador`, { metodo: 'PUT', cuerpo: { empleadoId } }), [['equipos']])

const aCuerpo = (f: EmpleadoForm) => ({
  ...f,
  sucursalId: f.sucursalId === '' ? null : f.sucursalId,
  equipoId: f.equipoId === '' ? null : f.equipoId,
})

export const useGuardarEmpleado = () =>
  useAccion(({ id, datos }: { id?: number; datos: EmpleadoForm }) =>
    api<Empleado>(id ? `/api/v1/empleados/${id}` : '/api/v1/empleados', { metodo: id ? 'PUT' : 'POST', cuerpo: aCuerpo(datos) }),
  [['empleados'], ['empleado']])

export const useTrasladar = () =>
  useAccion(({ id, datos }: { id: number; datos: { sucursalDestinoId: number; equipoDestinoId: number | null; fechaEfectiva: string; motivo: string } }) =>
    api<Empleado>(`/api/v1/empleados/${id}/traslados`, { metodo: 'POST', cuerpo: datos }), [['empleados'], ['empleado']])

export const useDesactivar = () =>
  useAccion(({ id, fecha, motivo }: { id: number; fecha: string; motivo: string }) =>
    api<Empleado>(`/api/v1/empleados/${id}/desactivar`, { metodo: 'POST', cuerpo: { fecha, motivo } }), [['empleados'], ['empleado']])

export const useReactivar = () =>
  useAccion((id: number) => api<Empleado>(`/api/v1/empleados/${id}/reactivar`, { metodo: 'POST' }), [['empleados'], ['empleado']])

/* ---------- Sprint 2 ---------- */

/** F5 · Turnos tipo de un equipo (ms-turnos). */
export const useConfigTurnos = (equipoId: number | '') =>
  useQuery({
    queryKey: ['turnos', equipoId],
    queryFn: () => api<ConfigTurno[]>(`/api/v1/turnos/config?equipoId=${equipoId}`),
    enabled: !!equipoId,
  })

export const useGuardarTurno = () =>
  useAccion(({ id, datos }: { id?: number; datos: ConfigTurnoForm }) =>
    api<ConfigTurno>(id ? `/api/v1/turnos/config/${id}` : '/api/v1/turnos/config', { metodo: id ? 'PUT' : 'POST', cuerpo: datos }),
  [['turnos']])

export const useEstadoTurno = () =>
  useAccion(({ id, activo }: { id: number; activo: boolean }) =>
    api<ConfigTurno>(`/api/v1/turnos/config/${id}/${activo ? 'activar' : 'desactivar'}`, { metodo: 'POST' }), [['turnos']])

export const useFinalizarTurno = () =>
  useAccion(({ id, vigenteHasta }: { id: number; vigenteHasta: string }) =>
    api<ConfigTurno>(`/api/v1/turnos/config/${id}/finalizar`, { metodo: 'POST', cuerpo: { vigenteHasta } }), [['turnos']])

/** F6 · Feriados que aplican a una sucursal (ms-organizacion). */
export const useFeriados = (anio: number, sucursalId: number | '') => {
  const p = new URLSearchParams({ desde: `${anio}-01-01`, hasta: `${anio}-12-31` })
  if (sucursalId) p.set('sucursalId', String(sucursalId))
  return useQuery({ queryKey: ['feriados', anio, sucursalId], queryFn: () => api<Feriado[]>(`/api/v1/feriados?${p}`) })
}

export const useCrearDiaEspecial = () =>
  useAccion((d: { sucursalId: number; fecha: string; nombre: string }) =>
    api<Feriado>('/api/v1/feriados', { metodo: 'POST', cuerpo: d }), [['feriados']])

export const useEliminarDiaEspecial = () =>
  useAccion((id: number) => api<void>(`/api/v1/feriados/${id}`, { metodo: 'DELETE' }), [['feriados']])

/** F7 · Disponibilidad de una persona (ms-empleados). */
export const useDisponibilidad = (empleadoId: number) =>
  useQuery({
    queryKey: ['disponibilidad', empleadoId],
    queryFn: () => api<Restriccion[]>(`/api/v1/empleados/${empleadoId}/disponibilidad`),
  })

export const useRegistrarRestriccion = () =>
  useAccion(({ empleadoId, datos }: { empleadoId: number; datos: { fechaDesde: string; fechaHasta: string; tipo: TipoRestriccion; motivo: string } }) =>
    api<Restriccion>(`/api/v1/empleados/${empleadoId}/disponibilidad`, { metodo: 'POST', cuerpo: datos }), [['disponibilidad']])

export const useEliminarRestriccion = () =>
  useAccion(({ empleadoId, id }: { empleadoId: number; id: number }) =>
    api<void>(`/api/v1/empleados/${empleadoId}/disponibilidad/${id}`, { metodo: 'DELETE' }), [['disponibilidad']])

/** F8 · Propuesta del mes (ms-asignacion) y calendario publicado (ms-turnos). */
const periodo = (equipoId: number | '', anio: number, mes: number) => `equipoId=${equipoId}&anio=${anio}&mes=${mes}`

export const usePropuesta = (equipoId: number | '', anio: number, mes: number) =>
  useQuery({
    queryKey: ['propuesta', equipoId, anio, mes],
    queryFn: () => api<Propuesta | undefined>(`/api/v1/propuestas?${periodo(equipoId, anio, mes)}`).then((p) => p ?? null),
    enabled: !!equipoId,
  })

export const useCalendario = (equipoId: number | '', anio: number, mes: number) =>
  useQuery({
    queryKey: ['calendario', equipoId, anio, mes],
    queryFn: () => api<Calendario | undefined>(`/api/v1/calendarios?${periodo(equipoId, anio, mes)}`).then((c) => c ?? null),
    enabled: !!equipoId,
  })

export const useHistorialCalendario = (equipoId: number | '', anio: number, mes: number, habilitado: boolean) =>
  useQuery({
    queryKey: ['calendario', equipoId, anio, mes, 'historial'],
    queryFn: () => api<CambioCalendario[]>(`/api/v1/calendarios/historial?${periodo(equipoId, anio, mes)}`),
    enabled: !!equipoId && habilitado,
  })

export const useGenerarPropuesta = () =>
  useAccion((d: { equipoId: number; anio: number; mes: number }) =>
    api<Propuesta>('/api/v1/propuestas', { metodo: 'POST', cuerpo: d }), [['propuesta']])

export const useEditarPropuesta = () =>
  useAccion(({ id, detalleId, empleadoId }: { id: number; detalleId: number; empleadoId: number }) =>
    api<Propuesta>(`/api/v1/propuestas/${id}/detalles/${detalleId}`, { metodo: 'PUT', cuerpo: { empleadoId } }), [['propuesta']])

export const usePublicarPropuesta = () =>
  useAccion((id: number) => api<Propuesta>(`/api/v1/propuestas/${id}/publicar`, { metodo: 'POST' }),
    [['propuesta'], ['calendario'], ['mis-turnos']])

/** CP-09 · Asignar a otra persona un turno liberado por un traslado o una desactivación. */
export const useReasignarTurno = () =>
  useAccion(({ asignacionId, empleadoId }: { asignacionId: number; empleadoId: number }) =>
    api<AsignacionCalendario>(`/api/v1/calendarios/asignaciones/${asignacionId}/reasignar`, { metodo: 'POST', cuerpo: { empleadoId } }),
    [['calendario'], ['mis-turnos'], ['reportes']])

export const useDescartarPropuesta = () =>
  useAccion((id: number) => api<Propuesta>(`/api/v1/propuestas/${id}/descartar`, { metodo: 'POST' }), [['propuesta']])

/** F9 · Mis turnos publicados. */
export const useMisTurnos = (anio: number, mes: number) =>
  useQuery({
    queryKey: ['mis-turnos', anio, mes],
    queryFn: () => api<MiTurno[]>(`/api/v1/calendarios/mis-turnos?anio=${anio}&mes=${mes}`),
  })

/** Directorio mínimo de la empresa (nombre, sucursal y equipo), visible para todos los roles. */
export const useDirectorio = () =>
  useQuery({ queryKey: ['directorio'], queryFn: () => api<PersonaDirectorio[]>('/api/v1/empleados/directorio'), staleTime: 60_000 })

/** CP-30 · Quiénes no pueden cubrir turnos en una fecha (solo identificadores, de toda la empresa). */
export const useNoDisponibles = (fecha: string | null) =>
  useQuery({
    queryKey: ['no-disponibles', fecha],
    queryFn: () => api<{ fecha: string; empleadoIds: number[] }>(`/api/v1/empleados/disponibilidad/no-disponibles?fecha=${fecha}`),
    enabled: !!fecha,
    staleTime: 30_000,
  })

/** F10 · Reemplazos con doble aprobación (ms-turnos). */
export const useReemplazos = (bandeja: boolean) =>
  useQuery({ queryKey: ['reemplazos', bandeja], queryFn: () => api<Reemplazo[]>(`/api/v1/reemplazos?bandeja=${bandeja}`) })

const invalidarReemplazos = [['reemplazos'], ['mis-turnos'], ['calendario'], ['reporte']]

export const useSolicitarReemplazo = () =>
  useAccion((d: { asignacionId: number; reemplazanteId: number; motivo: string }) =>
    api<Reemplazo>('/api/v1/reemplazos', { metodo: 'POST', cuerpo: d }), invalidarReemplazos)

export const useDecidirReemplazo = () =>
  useAccion(({ id, aprueba, comentario, version }: { id: number; aprueba: boolean; comentario?: string; version: number }) =>
    api<Reemplazo>(`/api/v1/reemplazos/${id}/${aprueba ? 'aprobar' : 'rechazar'}`, {
      metodo: 'POST', cuerpo: { comentario: comentario || null, version },
    }), invalidarReemplazos)

export const useCancelarReemplazo = () =>
  useAccion((id: number) => api<Reemplazo>(`/api/v1/reemplazos/${id}/cancelar`, { metodo: 'POST' }), invalidarReemplazos)

/** F11 · Reporte de equidad (ms-reportes). Meses en formato AAAA-MM. */
export const rutaReporte = (desde: string, hasta: string, sucursalId: number | '') =>
  `desde=${desde}&hasta=${hasta}${sucursalId ? `&sucursalId=${sucursalId}` : ''}`

export const useReporteEquidad = (desde: string, hasta: string, sucursalId: number | '') =>
  useQuery({
    queryKey: ['reporte', desde, hasta, sucursalId],
    queryFn: () => api<ReporteEquidad>(`/api/v1/reportes/equidad?${rutaReporte(desde, hasta, sucursalId)}`),
  })
