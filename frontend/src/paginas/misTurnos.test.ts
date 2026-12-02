import { describe, expect, it } from 'vitest'
import type { MiTurno } from '../api/tipos'
import { diasHasta, horasTurno, resumenMes } from './MisTurnos'

const t = (fecha: string, extra: Partial<MiTurno> = {}): MiTurno => ({
  asignacionId: Number(fecha.replace(/-/g, '')), fecha, turno: 'Sábado mañana', horaInicio: '09:00', horaFin: '14:00',
  equipoId: 1, sucursalId: 1, estado: 'ASIGNADO', cubroUnReemplazo: false, ...extra,
})

describe('Mis turnos (CP-11)', () => {
  it('calcula las horas de un turno, también si cruza la medianoche', () => {
    expect(horasTurno('09:00', '14:00')).toBe(5)
    expect(horasTurno('17:30', '21:00')).toBe(3.5)
    expect(horasTurno('22:00', '06:00')).toBe(8)
    expect(horasTurno(null, '06:00')).toBe(0)
  })

  it('resume el mes sin contar los turnos que cubre otra persona y destaca el próximo', () => {
    const r = resumenMes([
      t('2026-12-05'),
      t('2026-12-12', { estado: 'REEMPLAZADO' }),
      t('2026-12-19', { estado: 'REEMPLAZADO', cubroUnReemplazo: true }),
      t('2026-12-26', { horaInicio: '17:00', horaFin: '21:00' }),
    ], '2026-12-10')
    expect(r.turnos).toBe(3)
    expect(r.horas).toBe(14)
    expect(r.pendientes).toBe(2)
    expect(r.proximo?.fecha).toBe('2026-12-19')
  })

  it('cuenta los días que faltan', () => {
    expect(diasHasta('2026-12-10', '2026-12-10')).toBe(0)
    expect(diasHasta('2026-12-19', '2026-12-10')).toBe(9)
    expect(diasHasta('2027-01-01', '2026-12-31')).toBe(1)
  })
})
