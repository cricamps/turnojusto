import { describe, expect, it } from 'vitest'
import { avisoPendiente, limpiarCambiados } from './erroresFormulario'

describe('errores del formulario (D-18)', () => {
  const antes = { rut: '', nombres: '', correo: '' }
  const errores = { rut: 'El RUT es obligatorio', nombres: 'Los nombres son obligatorios', correo: 'Ingresa un correo válido' }

  it('al corregir un campo se limpia solo su mensaje y el aviso cuenta los que quedan', () => {
    const quedan = limpiarCambiados(errores, antes, { ...antes, nombres: 'Valentina' })
    expect(quedan).toEqual({ rut: 'El RUT es obligatorio', correo: 'Ingresa un correo válido' })
    expect(avisoPendiente(quedan)).toBe('Revisa 2 campo(s) antes de guardar.')
  })

  it('sin errores pendientes el aviso desaparece (también un 409 del servidor)', () => {
    const quedan = limpiarCambiados({}, antes, { ...antes, rut: '23.456.789-6' })
    expect(avisoPendiente(quedan)).toBeNull()
  })

  it('si nada cambió devuelve el mismo objeto', () => {
    expect(limpiarCambiados(errores, antes, antes)).toBe(errores)
  })

  it('los mensajes vacíos no cuentan como error', () => {
    expect(avisoPendiente({ rut: '' })).toBeNull()
  })
})
