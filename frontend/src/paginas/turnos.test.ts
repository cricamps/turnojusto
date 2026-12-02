import { describe, expect, it } from 'vitest'
import { agrupar, paraCalendario } from './Calendario'
import { validarTurno } from './Turnos'
import { fechaCorta } from '../util/formato'

const base = { equipoId: 1, nombre: 'Viernes tarde', diaSemana: 5, horaInicio: '18:00', horaFin: '22:00', personasRequeridas: 2, vigenteDesde: '2026-12-01', vigenteHasta: null }

describe('validarTurno (CP-26)', () => {
  it('acepta un turno válido', () => expect(validarTurno(base)).toEqual({}))
  it('rechaza 0 y 21 personas', () => {
    expect(validarTurno({ ...base, personasRequeridas: 0 }).personasRequeridas).toBe('Debe ser entre 1 y 20 personas')
    expect(validarTurno({ ...base, personasRequeridas: 21 }).personasRequeridas).toBe('Debe ser entre 1 y 20 personas')
  })
  it('rechaza horas iguales y vigencia invertida', () => {
    expect(validarTurno({ ...base, horaFin: '18:00' }).horaFin).toBeDefined()
    expect(validarTurno({ ...base, vigenteHasta: '2026-11-01' }).vigenteHasta).toBeDefined()
  })
})

describe('agrupar', () => {
  it('junta a las personas del mismo turno y fecha y marca los cupos que faltan', () => {
    const filas = agrupar([
      { fecha: '2026-12-11', configTurnoId: 1, empleadoId: 3, esExcepcion: false, motivoExcepcion: null },
      { fecha: '2026-12-04', configTurnoId: 1, empleadoId: 1, esExcepcion: false, motivoExcepcion: null },
      { fecha: '2026-12-04', configTurnoId: 1, empleadoId: 2, esExcepcion: false, motivoExcepcion: null },
    ], [{ fecha: '2026-12-11', configTurnoId: 1, cupos: 1 }])
    expect(filas.map((f) => f.fecha)).toEqual(['2026-12-04', '2026-12-11'])
    expect(filas[0].personas).toHaveLength(2)
    expect(filas[1].faltan).toBe(1)
  })
})

describe('fechaCorta', () => {
  it('muestra el día de la semana', () => expect(fechaCorta('2026-12-04')).toBe('vie 04-12'))
})

describe('paraCalendario (CP-09)', () => {
  const a = (id: number, empleadoId: number, estado: string, empleadoEfectivoId: number | null = null) => ({
    id, configTurnoId: 1, turno: 'Viernes tarde', horaInicio: '17:00', horaFin: '21:00', fecha: '2026-12-18',
    empleadoId, empleadoEfectivoId, estado, esExcepcion: false, motivoExcepcion: null,
  })
  it('muestra a quien cubre el turno y cuenta los liberados como cupos que faltan', () => {
    const [fila] = paraCalendario([a(1, 3002, 'REEMPLAZADO', 3004), a(2, 3003, 'ASIGNADO'), a(3, 3005, 'LIBERADO')])
    expect(fila.personas.map((p) => p.empleadoId)).toEqual([3004, 3003])
    expect(fila.faltan).toBe(1)
  })
})
