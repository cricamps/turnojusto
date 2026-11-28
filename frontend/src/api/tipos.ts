/** Tipos de las respuestas de ms-organizacion y ms-empleados. */
export type Rol = 'ADMINISTRADOR' | 'COORDINADOR' | 'EMPLEADO'
export type EstadoEmpleado = 'ACTIVO' | 'INACTIVO'

export interface Perfil {
  empleadoId: number
  empresaId: number
  sucursalId: number
  equipoId: number | null
  rol: Rol
  nombre: string
  correo: string
}

export interface Empresa {
  id: number
  rut: string
  razonSocial: string
  nombreFantasia: string | null
  correoContacto: string
  telefono: string | null
  estado: string
  version: number
}

export interface Region {
  codigo: string
  nombre: string
}

export interface Sucursal {
  id: number
  empresaId: number
  codigo: string
  nombre: string
  direccion: string
  comuna: string
  regionCodigo: string
  horaApertura: string
  horaCierre: string
  estado: 'ACTIVA' | 'INACTIVA'
  equipos: number
  version: number
}

export type SucursalForm = Pick<Sucursal, 'codigo' | 'nombre' | 'direccion' | 'comuna' | 'regionCodigo' | 'horaApertura' | 'horaCierre'>

export interface Equipo {
  id: number
  sucursalId: number
  nombre: string
  descripcion: string | null
  estado: 'ACTIVO' | 'INACTIVO'
  coordinadorEmpleadoId: number | null
  coordinadorDesde: string | null
  version: number
}

export interface Empleado {
  id: number
  empresaId: number
  sucursalId: number
  equipoId: number | null
  rut: string
  nombres: string
  apellidos: string
  correo: string
  telefono: string | null
  cargo: string | null
  rol: Rol
  fechaIngresoRotacion: string
  estado: EstadoEmpleado
  fechaDesactivacion: string | null
  motivoDesactivacion: string | null
  cuentaVinculada: boolean
  version: number
}

export interface EmpleadoForm {
  rut: string
  nombres: string
  apellidos: string
  correo: string
  telefono: string
  cargo: string
  rol: Rol
  sucursalId: number | ''
  equipoId: number | ''
  fechaIngresoRotacion: string
}

export interface Traslado {
  id: number
  sucursalOrigenId: number
  sucursalDestinoId: number
  equipoOrigenId: number | null
  equipoDestinoId: number | null
  fechaEfectiva: string
  motivo: string | null
}

export interface Pagina<T> {
  contenido: T[]
  total: number
  pagina: number
  tamano: number
  totalPaginas: number
}

/* ---------- Sprint 2: turnos, feriados, disponibilidad y propuesta (ms-turnos, ms-asignacion) ---------- */

export interface ConfigTurno {
  id: number
  equipoId: number
  sucursalId: number
  nombre: string
  diaSemana: number
  horaInicio: string
  horaFin: string
  personasRequeridas: number
  vigenteDesde: string
  vigenteHasta: string | null
  activo: boolean
  fueraDeHorario: boolean
  version: number
}

export interface ConfigTurnoForm {
  equipoId: number
  nombre: string
  diaSemana: number
  horaInicio: string
  horaFin: string
  personasRequeridas: number
  vigenteDesde: string
  vigenteHasta: string | null
}

export type AlcanceFeriado = 'NACIONAL' | 'REGIONAL' | 'SUCURSAL'

export interface Feriado {
  id: number
  fecha: string
  nombre: string
  alcance: AlcanceFeriado
  regionCodigo: string | null
  sucursalId: number | null
  irrenunciable: boolean
  editable: boolean
}

export type TipoRestriccion = 'NO_PUEDE' | 'VACACIONES' | 'LICENCIA' | 'PERMISO'

export interface Restriccion {
  id: number
  empleadoId: number
  fechaDesde: string
  fechaHasta: string
  tipo: TipoRestriccion
  motivo: string | null
  eliminable: boolean
}

export interface CuotaPropuesta {
  empleadoId: number
  capacidad: number
  cuotaEsperada: number
  asignados: number
  deficitPrevio: number
  desviacion: number
}

export interface DetallePropuesta {
  id: number
  configTurnoId: number
  fecha: string
  empleadoId: number
  esExcepcion: boolean
  motivoExcepcion: string | null
  editadoManual: boolean
  empleadoOriginalId: number | null
}

export interface ExcepcionPropuesta {
  configTurnoId: number
  fecha: string
  tipo: 'COBERTURA_INCOMPLETA' | 'SOBRE_CUOTA'
  empleadoId: number | null
  cupos: number
  motivo: string
}

export interface Propuesta {
  id: number
  equipoId: number
  sucursalId: number
  anio: number
  mes: number
  estado: 'GENERADA' | 'AJUSTADA' | 'PUBLICADA' | 'DESCARTADA'
  totalTurnosPersona: number
  sumaCapacidad: number
  desviacionMaxima: number
  pctExcepciones: number
  duracionMs: number | null
  turnosOmitidos: number
  calendarioId: number | null
  generadaEn: string
  publicadaEn: string | null
  version: number
  cumpleCriterio: boolean
  cuotas: CuotaPropuesta[]
  detalles: DetallePropuesta[]
  excepciones: ExcepcionPropuesta[]
}

export interface AsignacionCalendario {
  id: number
  configTurnoId: number
  turno: string
  horaInicio: string | null
  horaFin: string | null
  fecha: string
  empleadoId: number
  empleadoEfectivoId: number | null
  estado: string
  esExcepcion: boolean
  motivoExcepcion: string | null
}

export interface Calendario {
  id: number
  equipoId: number
  sucursalId: number
  anio: number
  mes: number
  version: number
  estado: string
  propuestaId: number | null
  publicadoEn: string
  asignaciones: AsignacionCalendario[]
}

export interface CambioCalendario {
  id: number
  calendarioId: number
  asignacionTurnoId: number | null
  tipoCambio: string
  valorAnterior: string | null
  valorNuevo: string | null
  realizadoPor: string
  realizadoEn: string
}

export interface MiTurno {
  asignacionId: number
  fecha: string
  turno: string
  horaInicio: string | null
  horaFin: string | null
  equipoId: number
  sucursalId: number
  estado: string
  cubroUnReemplazo: boolean
}

/** F10 · Reemplazos con doble aprobación. */
export type EstadoReemplazo = 'SOLICITADO' | 'APROBACION_PARCIAL' | 'APROBADO' | 'RECHAZADO' | 'CANCELADO' | 'VENCIDO'
export type LadoDecision = 'DESTINO' | 'ORIGEN'

export interface Reemplazo {
  id: number
  estado: EstadoReemplazo
  tipo: 'INTERNO' | 'ENTRE_SUCURSALES'
  motivo: string
  asignacionId: number
  fecha: string
  turno: string
  horaInicio: string | null
  horaFin: string | null
  equipoId: number | null
  sucursalId: number
  solicitanteId: number
  reemplazanteId: number
  sucursalReemplazanteId: number
  decisionDestino: 'APROBADO' | 'RECHAZADO' | null
  destinoCoordinadorId: number | null
  destinoDecididoEn: string | null
  destinoComentario: string | null
  decisionOrigen: 'APROBADO' | 'RECHAZADO' | null
  origenCoordinadorId: number | null
  origenDecididoEn: string | null
  origenComentario: string | null
  creadoEn: string
  version: number
  puedoDecidir: LadoDecision | null
  puedoCancelar: boolean
}

/** Directorio mínimo de la empresa (sin RUT ni correo). */
export interface PersonaDirectorio {
  id: number
  nombre: string
  sucursalId: number
  equipoId: number | null
  rol: Rol
}

/** F11 · Reporte de equidad. */
export interface FilaPersonaReporte {
  empleadoId: number
  nombre: string
  sucursalId: number
  sucursal: string
  equipoId: number | null
  equipo: string
  asignados: number
  cubiertos: number
  reemplazosDados: number
  reemplazosRecibidos: number
  capacidad: number
  cuotaEsperada: number
  desviacion: number
  promedioMensual: number
  excepciones: number
}

export interface FilaSucursalReporte {
  sucursalId: number
  nombre: string
  turnosPersona: number
  personas: number
  promedioPorPersona: number
  promedioMensualPorPersona: number
  desviacionMaxima: number
  excepciones: number
  pctExcepciones: number
  reemplazos: number
  reemplazosEntreSucursales: number
  cumpleCriterio: boolean
}

export interface FilaMesReporte {
  mes: string
  turnosPersona: number
  personas: number
  promedioPorPersona: number
  excepciones: number
  reemplazos: number
}

export interface ReporteEquidad {
  desde: string
  hasta: string
  meses: number
  sucursalId: number | null
  generadoEn: string
  consolidado: Omit<FilaSucursalReporte, 'sucursalId' | 'nombre'> & { sucursales: number }
  sucursales: FilaSucursalReporte[]
  personas: FilaPersonaReporte[]
  porMes: FilaMesReporte[]
  avisos: string[]
}
