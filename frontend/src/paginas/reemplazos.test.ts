import { describe, expect, it } from 'vitest'
import type { Reemplazo } from '../api/tipos'
import { pasosAprobacion, rangoMeses, reemplazantesPosibles, tonoDesviacion, turnosCedibles } from '../util/reemplazos'

const base: Reemplazo = {
  id: 55, estado: 'SOLICITADO', tipo: 'ENTRE_SUCURSALES', motivo: 'Viaje', asignacionId: 7, fecha: '2026-12-04',
  turno: 'Viernes tarde', horaInicio: '17:00', horaFin: '21:00', equipoId: 2001, sucursalId: 1001, solicitanteId: 3002,
  reemplazanteId: 3010, sucursalReemplazanteId: 1002, decisionDestino: null, destinoCoordinadorId: null,
  destinoDecididoEn: null, destinoComentario: null, decisionOrigen: null, origenCoordinadorId: null, origenDecididoEn: null,
  origenComentario: null, creadoEn: '2026-11-30T10:00:00-03:00', version: 0, puedoDecidir: null, puedoCancelar: true,
}

describe('F10 · pasos de la doble aprobación', () => {
  it('CP-33: entre sucursales muestra destino y origen pendientes', () => {
    const pasos = pasosAprobacion(base)
    expect(pasos.map((p) => [p.lado, p.estado])).toEqual([['DESTINO', 'PENDIENTE'], ['ORIGEN', 'PENDIENTE']])
  })

  it('CP-33: un reemplazo interno solo pide la decisión de destino', () => {
    expect(pasosAprobacion({ ...base, tipo: 'INTERNO' })).toHaveLength(1)
  })

  it('CP-33: tras un rechazo, la decisión faltante ya no se pide', () => {
    const r = { ...base, estado: 'RECHAZADO' as const, decisionDestino: 'RECHAZADO' as const, destinoComentario: 'Sin cobertura' }
    expect(pasosAprobacion(r).map((p) => p.estado)).toEqual(['RECHAZADO', 'NO_SE_PIDE'])
  })
})

describe('F10 · turnos que se pueden ceder', () => {
  const t = (id: number, fecha: string, estado = 'ASIGNADO', cubro = false) => ({ asignacionId: id, fecha, estado, cubroUnReemplazo: cubro })
  it('solo futuros, con su titular y sin una solicitud abierta', () => {
    const lista = [t(1, '2026-11-27'), t(2, '2026-12-04'), t(3, '2026-12-05', 'REEMPLAZADO'), t(4, '2026-12-11', 'ASIGNADO', true), t(5, '2026-12-12')]
    expect(turnosCedibles(lista, '2026-11-28', [5]).map((x) => x.asignacionId)).toEqual([2])
  })
})

describe('F11 · reportes', () => {
  it('marca en alerta una desviación mayor a 1 turno', () => {
    expect(tonoDesviacion(0.67)).toBe('ok')
    expect(tonoDesviacion(-1)).toBe('ok')
    expect(tonoDesviacion(-1.67)).toBe('alerta')
  })

  it('cuenta los meses del rango cruzando el año', () => {
    expect(rangoMeses('2026-11', '2027-02')).toEqual(['2026-11', '2026-12', '2027-01', '2027-02'])
    expect(rangoMeses('2026-12', '2026-11')).toEqual([])
  })
})

describe('CP-30 · reemplazantes que se ofrecen', () => {
  const dir = [
    { id: 3002, nombre: 'Valentina Rojas', sucursalId: 1001, equipoId: 2001 },
    { id: 3003, nombre: 'Matías González', sucursalId: 1001, equipoId: 2001 },
    { id: 3004, nombre: 'Benjamín Martínez', sucursalId: 1001, equipoId: 2002 },
    { id: 3010, nombre: 'Antonia Pérez', sucursalId: 1002, equipoId: 2003 },
  ]
  const yo = { empleadoId: 3002, equipoId: 2001, sucursalId: 1001 }

  it('CP-30: no ofrece a quien registró que no puede ese día ni a la solicitante', () => {
    expect(reemplazantesPosibles(dir, yo, [3003]).map((p) => p.id)).toEqual([3004, 3010])
  })

  it('CP-30: sin restricciones ordena mi equipo, mi sucursal y luego otras sucursales', () => {
    expect(reemplazantesPosibles(dir, yo, []).map((p) => p.id)).toEqual([3003, 3004, 3010])
  })
})
