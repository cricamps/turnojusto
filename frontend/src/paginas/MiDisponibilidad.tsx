import type { Perfil } from '../api/tipos'
import { Encabezado } from '../componentes/Comunes'
import { Disponibilidad } from '../componentes/Disponibilidad'

/** F7 · El empleado registra los días en que no puede cubrir turnos. */
export function MiDisponibilidad({ perfil }: { perfil: Perfil }) {
  return (
    <>
      <Encabezado titulo="Mi disponibilidad" subtitulo="Avisa con anticipación los días en que no puedes cubrir turnos" />
      <Disponibilidad empleadoId={perfil.empleadoId} rol={perfil.rol} />
    </>
  )
}
