import type { Rol } from '../api/tipos'

export const nombreRol: Record<Rol, string> = {
  ADMINISTRADOR: 'Administrador',
  COORDINADOR: 'Coordinador',
  EMPLEADO: 'Empleado',
}

/** 2026-11-20 → 20-11-2026 */
export const fecha = (iso: string | null | undefined) => (iso ? iso.split('-').reverse().join('-') : '—')

export const hoyIso = () => {
  const d = new Date()
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

export const iniciales = (nombre: string) =>
  nombre.split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase()

const colores = ['#0f766e', '#2563eb', '#db2777', '#ea580c', '#7c3aed', '#059669', '#b45309', '#475569']
export const colorAvatar = (texto: string) =>
  colores[[...texto].reduce((a, c) => a + c.charCodeAt(0), 0) % colores.length]

export const saludo = () => {
  const h = new Date().getHours()
  return h < 12 ? 'Buenos días' : h < 20 ? 'Buenas tardes' : 'Buenas noches'
}

export const diasSemana = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo']
const diasCortos = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb']
export const meses = ['Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio', 'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre']

/** 2026-12-04 → vie 04-12 */
export const fechaCorta = (iso: string) => {
  const [a, m, d] = iso.split('-').map(Number)
  return `${diasCortos[new Date(a, m - 1, d).getDay()]} ${String(d).padStart(2, '0')}-${String(m).padStart(2, '0')}`
}

/** Mes siguiente al actual (lo que normalmente se planifica). */
export const mesSiguiente = () => {
  const d = new Date()
  return d.getMonth() === 11 ? { anio: d.getFullYear() + 1, mes: 1 } : { anio: d.getFullYear(), mes: d.getMonth() + 2 }
}

/** Número con coma decimal (es-CL). */
export const decimal = (n: number, dec = 2) => n.toLocaleString('es-CL', { minimumFractionDigits: dec, maximumFractionDigits: dec })

export const nombreRestriccion: Record<string, string> = {
  NO_PUEDE: 'No puede', VACACIONES: 'Vacaciones', LICENCIA: 'Licencia', PERMISO: 'Permiso',
}

/** Fecha y hora local de Chile a partir de un instante ISO. */
export const fechaHora = (iso: string | null | undefined) =>
  iso ? new Date(iso).toLocaleString('es-CL', { timeZone: 'America/Santiago', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—'
