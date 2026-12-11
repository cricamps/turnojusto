import { useEffect, useRef, useState } from 'react'

/**
 * Quita los errores de los campos cuyo valor cambió (defecto D-18). Los valores vacíos que deja
 * una validación por campo («rut: ''») no cuentan como error.
 */
export function limpiarCambiados<T extends object>(errores: Record<string, string>, antes: T, ahora: T): Record<string, string> {
  const cambiados = (Object.keys(ahora) as (keyof T)[]).filter((k) => antes[k] !== ahora[k]).map(String)
  if (!cambiados.length) return errores
  const quedan: Record<string, string> = {}
  for (const [k, v] of Object.entries(errores)) if (v && !cambiados.includes(k)) quedan[k] = v
  return quedan
}

/** Texto del aviso superior según los errores que siguen pendientes. */
export function avisoPendiente(errores: Record<string, string>): string | null {
  const n = Object.values(errores).filter(Boolean).length
  return n ? `Revisa ${n} campo(s) antes de guardar.` : null
}

/**
 * Estado de errores de un formulario. Al corregir un campo se limpia su mensaje y el aviso
 * superior se actualiza (o desaparece, también cuando era un error del servidor como un 409),
 * en vez de quedar en rojo hasta el siguiente intento de guardar.
 */
export function useErroresFormulario<T extends object>(valores: T) {
  const [errores, setErrores] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const anterior = useRef(valores)
  const actuales = useRef(errores)
  actuales.current = errores
  useEffect(() => {
    const antes = anterior.current
    anterior.current = valores
    if (antes === valores) return
    const quedan = limpiarCambiados(actuales.current, antes, valores)
    if (quedan === actuales.current) return
    setErrores(quedan)
    setError(avisoPendiente(quedan))
  }, [valores])
  return { errores, setErrores, error, setError }
}
