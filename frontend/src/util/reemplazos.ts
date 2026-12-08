import type { EstadoReemplazo, Reemplazo } from '../api/tipos'

export const nombreEstadoReemplazo: Record<EstadoReemplazo, string> = {
  SOLICITADO: 'Solicitado',
  APROBACION_PARCIAL: 'Aprobación parcial',
  APROBADO: 'Aprobado',
  RECHAZADO: 'Rechazado',
  CANCELADO: 'Cancelado',
  VENCIDO: 'Vencido',
}

export const colorEstadoReemplazo: Record<EstadoReemplazo, { bg: string; fg: string }> = {
  SOLICITADO: { bg: '#e0f2fe', fg: '#0369a1' },
  APROBACION_PARCIAL: { bg: '#fef3c7', fg: '#92400e' },
  APROBADO: { bg: '#dcfce7', fg: '#15803d' },
  RECHAZADO: { bg: '#fee2e2', fg: '#b91c1c' },
  CANCELADO: { bg: '#f1f5f9', fg: '#475569' },
  VENCIDO: { bg: '#f1f5f9', fg: '#475569' },
}

export interface PasoAprobacion {
  lado: 'DESTINO' | 'ORIGEN'
  titulo: string
  estado: 'APROBADO' | 'RECHAZADO' | 'PENDIENTE' | 'NO_SE_PIDE'
  comentario: string | null
  coordinadorId: number | null
  fecha: string | null
}

/**
 * Pasos de la doble aprobación para mostrar en la tarjeta. Destino siempre; origen solo entre
 * sucursales. Si la solicitud se cerró (rechazada, cancelada o vencida), lo que quedó sin decidir
 * ya no se pide.
 */
export function pasosAprobacion(r: Reemplazo): PasoAprobacion[] {
  const abierta = r.estado === 'SOLICITADO' || r.estado === 'APROBACION_PARCIAL'
  const paso = (lado: 'DESTINO' | 'ORIGEN', titulo: string, decision: 'APROBADO' | 'RECHAZADO' | null,
    comentario: string | null, coordinadorId: number | null, fecha: string | null): PasoAprobacion => ({
    lado, titulo, comentario, coordinadorId, fecha, estado: decision ?? (abierta ? 'PENDIENTE' : 'NO_SE_PIDE'),
  })
  const pasos = [paso('DESTINO', 'Sucursal del turno acepta', r.decisionDestino, r.destinoComentario,
    r.destinoCoordinadorId, r.destinoDecididoEn)]
  if (r.tipo === 'ENTRE_SUCURSALES') {
    pasos.push(paso('ORIGEN', 'Sucursal del reemplazante autoriza', r.decisionOrigen, r.origenComentario,
      r.origenCoordinadorId, r.origenDecididoEn))
  }
  return pasos
}

/** Turnos que se pueden ceder: futuros, aún con su titular y sin una solicitud abierta. */
export function turnosCedibles<T extends { asignacionId: number; fecha: string; estado: string; cubroUnReemplazo: boolean }>(
  turnos: T[], hoy: string, abiertas: number[]): T[] {
  return turnos.filter((t) => t.fecha >= hoy && t.estado === 'ASIGNADO' && !t.cubroUnReemplazo
    && !abiertas.includes(t.asignacionId))
}

/**
 * CP-30 · Personas que se pueden proponer como reemplazante: no yo y no quienes registraron que no
 * pueden ese día. Orden: mi equipo, mi sucursal y después las demás sucursales, por nombre.
 */
export function reemplazantesPosibles<P extends { id: number; nombre: string; sucursalId: number; equipoId: number | null }>(
  directorio: P[], yo: { empleadoId: number | null; equipoId: number | null; sucursalId: number | null }, noDisponibles: number[]): P[] {
  const fuera = new Set(noDisponibles)
  const peso = (p: P) => (p.equipoId === yo.equipoId && p.equipoId != null ? 0 : p.sucursalId === yo.sucursalId ? 1 : 2)
  return directorio.filter((p) => p.id !== yo.empleadoId && !fuera.has(p.id))
    .sort((a, b) => peso(a) - peso(b) || a.nombre.localeCompare(b.nombre))
}

/** Tono de la desviación d respecto del criterio |d| ≤ 1. */
export function tonoDesviacion(d: number): 'ok' | 'alerta' {
  return Math.abs(d) <= 1 + 1e-9 ? 'ok' : 'alerta'
}

/** Meses AAAA-MM entre dos meses, ambos incluidos. */
export function rangoMeses(desde: string, hasta: string): string[] {
  const [ad, md] = desde.split('-').map(Number)
  const [ah, mh] = hasta.split('-').map(Number)
  const lista: string[] = []
  for (let a = ad, m = md; a < ah || (a === ah && m <= mh); m === 12 ? (a++, m = 1) : m++) {
    lista.push(`${a}-${String(m).padStart(2, '0')}`)
    if (lista.length > 36) break
  }
  return lista
}
