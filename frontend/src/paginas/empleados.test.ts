import { describe, expect, it } from 'vitest'
import type { Perfil } from '../api/tipos'
import { puedeEditarFicha, puedeRegistrar, rolesAsignables } from './EmpleadoPanel'

const perfil = (rol: Perfil['rol']): Perfil =>
  ({ empleadoId: 1, empresaId: 1000, sucursalId: 1001, equipoId: null, rol, nombre: 'X', correo: 'x@demo.cl' }) as Perfil

describe('Registro y edición de fichas por rol (CP-20 a CP-24, CP-34)', () => {
  it('CP-20: el Administrador y el Coordinador registran; el Empleado no', () => {
    expect(puedeRegistrar(perfil('ADMINISTRADOR'))).toBe(true)
    expect(puedeRegistrar(perfil('COORDINADOR'))).toBe(true)
    expect(puedeRegistrar(perfil('EMPLEADO'))).toBe(false)
  })

  it('CP-24: el Coordinador edita solo personas con rol Empleado de su sucursal', () => {
    const coord = perfil('COORDINADOR')
    expect(puedeEditarFicha(coord, { sucursalId: 1001, rol: 'EMPLEADO' })).toBe(true)
    expect(puedeEditarFicha(coord, { sucursalId: 1002, rol: 'EMPLEADO' })).toBe(false)
    expect(puedeEditarFicha(coord, { sucursalId: 1001, rol: 'COORDINADOR' })).toBe(false)
    expect(puedeEditarFicha(perfil('ADMINISTRADOR'), { sucursalId: 1002, rol: 'COORDINADOR' })).toBe(true)
  })

  it('CP-34: el Coordinador solo asigna el rol Empleado', () => {
    expect(rolesAsignables(perfil('COORDINADOR'))).toEqual(['EMPLEADO'])
    expect(rolesAsignables(perfil('ADMINISTRADOR'))).toHaveLength(3)
  })
})
