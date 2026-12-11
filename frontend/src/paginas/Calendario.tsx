import AutoFixIcon from '@mui/icons-material/AutoFixHighOutlined'
import CheckIcon from '@mui/icons-material/CheckCircleOutline'
import EditIcon from '@mui/icons-material/Edit'
import FunctionsIcon from '@mui/icons-material/FunctionsOutlined'
import PublishIcon from '@mui/icons-material/PublishOutlined'
import SpeedIcon from '@mui/icons-material/SpeedOutlined'
import TimelineIcon from '@mui/icons-material/TimelineOutlined'
import WarningIcon from '@mui/icons-material/WarningAmberOutlined'
import EventBusyIcon from '@mui/icons-material/EventBusyOutlined'
import {
  Alert, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, List, ListItemButton, ListItemText, MenuItem,
  Paper, Skeleton, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Tooltip, Typography,
} from '@mui/material'
import { useEffect, useMemo, useState } from 'react'
import {
  useCalendario, useConfigTurnos, useDescartarPropuesta, useEditarPropuesta, useEmpleados, useEquipos, useGenerarPropuesta,
  useHistorialCalendario, usePropuesta, usePublicarPropuesta, useReasignarTurno, useSucursales,
} from '../api/hooks'
import type { AsignacionCalendario, CuotaPropuesta, DetallePropuesta, Empleado, Perfil, Propuesta } from '../api/tipos'
import { AvatarPersona, Encabezado, Kpi, Vacio } from '../componentes/Comunes'
import { useAvisar } from '../componentes/Notificador'
import { decimal, fechaCorta, fechaHora, hoyIso, meses, mesSiguiente } from '../util/formato'

interface Fila {
  clave: string
  fecha: string
  configTurnoId: number
  personas: { detalle?: DetallePropuesta; empleadoId: number; excepcion: boolean; motivo: string | null }[]
  faltan: number
}

/** Agrupa las asignaciones por fecha y turno para mostrarlas como calendario. */
export function agrupar(items: { fecha: string; configTurnoId: number; empleadoId: number; esExcepcion: boolean; motivoExcepcion: string | null; detalle?: DetallePropuesta }[],
  faltantes: { fecha: string; configTurnoId: number; cupos: number }[] = []): Fila[] {
  const filas = new Map<string, Fila>()
  const fila = (f: string, t: number) => {
    const clave = `${f}|${t}`
    if (!filas.has(clave)) filas.set(clave, { clave, fecha: f, configTurnoId: t, personas: [], faltan: 0 })
    return filas.get(clave)!
  }
  items.forEach((i) => fila(i.fecha, i.configTurnoId).personas.push({ detalle: i.detalle, empleadoId: i.empleadoId, excepcion: i.esExcepcion, motivo: i.motivoExcepcion }))
  faltantes.forEach((x) => { fila(x.fecha, x.configTurnoId).faltan += x.cupos })
  return [...filas.values()].sort((a, b) => a.clave.localeCompare(b.clave))
}

/**
 * Calendario publicado listo para agrupar: cada turno muestra a quien lo cubre (titular o
 * reemplazante) y los turnos liberados por un traslado o una desactivación cuentan como cupos que faltan.
 */
export function paraCalendario(asignaciones: AsignacionCalendario[]) {
  const items = asignaciones.filter((a) => a.estado !== 'LIBERADO')
    .map((a) => ({ ...a, empleadoId: a.empleadoEfectivoId ?? a.empleadoId }))
  const faltantes = asignaciones.filter((a) => a.estado === 'LIBERADO')
    .map((a) => ({ fecha: a.fecha, configTurnoId: a.configTurnoId, cupos: 1 }))
  return agrupar(items, faltantes)
}

/** CP-09 · Asignar un turno liberado a otra persona del equipo. */
function ReasignarDialogo({ asignacion, personas, nombreTurno, alCerrar }: {
  asignacion: AsignacionCalendario | null; personas: Map<number, Empleado>; nombreTurno: string; alCerrar: () => void
}) {
  const reasignar = useReasignarTurno()
  const avisar = useAvisar()
  const [error, setError] = useState<string | null>(null)
  useEffect(() => setError(null), [asignacion])
  if (!asignacion) return null
  const candidatos = [...personas.values()].filter((p) => p.estado === 'ACTIVO' && p.id !== asignacion.empleadoId)
  return (
    <Dialog open onClose={alCerrar} fullWidth maxWidth="xs">
      <DialogTitle>Asignar turno liberado · {fechaCorta(asignacion.fecha)}</DialogTitle>
      <DialogContent>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
          {nombreTurno}. Elige a otra persona del equipo; recibirá un aviso por correo y el turno sumará a su acumulado.
        </Typography>
        <List dense>
          {candidatos.map((p) => (
            <ListItemButton key={p.id} disabled={reasignar.isPending} onClick={() => reasignar.mutate({ asignacionId: asignacion.id, empleadoId: p.id }, {
              onSuccess: () => { avisar(`Turno asignado a ${p.nombres} ${p.apellidos}`); alCerrar() },
              onError: (e) => setError(e.message),
            })}>
              <AvatarPersona nombre={`${p.nombres} ${p.apellidos}`} tamano={28} />
              <ListItemText sx={{ ml: 1.5 }} primary={`${p.nombres} ${p.apellidos}`} secondary={p.cargo ?? undefined} />
            </ListItemButton>
          ))}
        </List>
      </DialogContent>
      <DialogActions><Button onClick={alCerrar}>Cancelar</Button></DialogActions>
    </Dialog>
  )
}

const tipoCambio: Record<string, string> = {
  PUBLICACION: 'Publicación', EDICION: 'Cambio manual', REEMPLAZO: 'Reemplazo', LIBERACION: 'Turno liberado', REASIGNACION: 'Reasignación',
}

/** Desviación con color y texto (nunca solo color). */
function Desviacion({ d }: { d: number }) {
  const ok = Math.abs(d) <= 1 + 1e-9
  return (
    <Chip size="small" label={`${d > 0 ? '+' : ''}${decimal(d)}`}
      sx={{ height: 22, bgcolor: ok ? '#dcfce7' : '#fee2e2', color: ok ? '#15803d' : '#991b1b', fontVariantNumeric: 'tabular-nums' }} />
  )
}

/** Fechas ISO (aaaa-mm-dd): se comparan como texto. Sin ficha cargada se deja decidir al servidor. */
export function puedeEseDia(p: Empleado | undefined, fecha: string): boolean {
  if (!p) return true
  if (p.fechaIngresoRotacion && p.fechaIngresoRotacion > fecha) return false
  if (p.fechaDesactivacion && p.fechaDesactivacion <= fecha) return false
  return true
}

function CambiarPersonaDialogo({ propuesta, detalle, personas, alCerrar }: {
  propuesta: Propuesta; detalle: DetallePropuesta | null; personas: Map<number, Empleado>; alCerrar: () => void
}) {
  const editar = useEditarPropuesta()
  const avisar = useAvisar()
  const [error, setError] = useState<string | null>(null)
  useEffect(() => setError(null), [detalle])
  if (!detalle) return null
  const enElTurno = new Set(propuesta.detalles.filter((d) => d.fecha === detalle.fecha && d.configTurnoId === detalle.configTurnoId).map((d) => d.empleadoId))
  // D-21: no se ofrece a quien ese día aún no ingresa a la rotación o ya fue desactivado.
  const candidatos = propuesta.cuotas.filter((c) => !enElTurno.has(c.empleadoId) && puedeEseDia(personas.get(c.empleadoId), detalle.fecha))
    .sort((a, b) => (b.cuotaEsperada + b.deficitPrevio - b.asignados) - (a.cuotaEsperada + a.deficitPrevio - a.asignados))
  const actual = personas.get(detalle.empleadoId)
  return (
    <Dialog open onClose={alCerrar} fullWidth maxWidth="xs">
      <DialogTitle>Cambiar persona · {fechaCorta(detalle.fecha)}</DialogTitle>
      <DialogContent>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
          Hoy está {actual ? `${actual.nombres} ${actual.apellidos}` : `la persona ${detalle.empleadoId}`}. Arriba aparecen quienes tienen más turnos pendientes respecto de su cuota.
        </Typography>
        <List dense>
          {candidatos.map((c) => {
            const p = personas.get(c.empleadoId)
            const pendiente = c.cuotaEsperada + c.deficitPrevio - c.asignados
            return (
              <ListItemButton key={c.empleadoId} disabled={editar.isPending} onClick={() => editar.mutate({ id: propuesta.id, detalleId: detalle.id, empleadoId: c.empleadoId }, {
                onSuccess: () => { avisar('Turno actualizado; la cuota de cada persona se recalculó'); alCerrar() },
                onError: (e) => setError(e.message),
              })}>
                <AvatarPersona nombre={p ? `${p.nombres} ${p.apellidos}` : String(c.empleadoId)} tamano={28} />
                <ListItemText sx={{ ml: 1.5 }} primary={p ? `${p.nombres} ${p.apellidos}` : `Persona ${c.empleadoId}`}
                  secondary={`${c.asignados} asignados · cuota ${decimal(c.cuotaEsperada + c.deficitPrevio, 1)} · ${pendiente >= 0 ? 'le faltan' : 'le sobran'} ${decimal(Math.abs(pendiente), 1)}`} />
              </ListItemButton>
            )
          })}
        </List>
        {candidatos.length === 0 && <Typography variant="body2" sx={{ mb: 1 }}>No hay otra persona del equipo que pueda tomar este turno.</Typography>}
        <Typography variant="caption" color="text.secondary">Solo aparecen quienes ya están en la rotación ese día. Si la persona registró que no puede ese día, el sistema no permite el cambio.</Typography>
      </DialogContent>
      <DialogActions><Button onClick={alCerrar}>Cancelar</Button></DialogActions>
    </Dialog>
  )
}

function TablaEquidad({ cuotas, personas }: { cuotas: CuotaPropuesta[]; personas: Map<number, Empleado> }) {
  return (
    <Table size="small">
      <TableHead>
        <TableRow>
          <TableCell>Persona</TableCell>
          <TableCell align="right"><Tooltip title="Turnos del mes en que podía ser asignada"><span>Capacidad c</span></Tooltip></TableCell>
          <TableCell align="right"><Tooltip title="e = T × c / Σc"><span>Cuota e</span></Tooltip></TableCell>
          <TableCell align="right"><Tooltip title="Turnos que se le deben de meses anteriores (negativo: cubrió de más)"><span>Déficit previo</span></Tooltip></TableCell>
          <TableCell align="right">Asignados</TableCell>
          <TableCell align="right"><Tooltip title="d = asignados − (e + déficit previo); meta |d| ≤ 1"><span>Desviación d</span></Tooltip></TableCell>
        </TableRow>
      </TableHead>
      <TableBody>
        {cuotas.map((c) => {
          const p = personas.get(c.empleadoId)
          return (
            <TableRow key={c.empleadoId}>
              <TableCell>
                <Stack direction="row" spacing={1} alignItems="center">
                  <AvatarPersona nombre={p ? `${p.nombres} ${p.apellidos}` : String(c.empleadoId)} tamano={24} />
                  <span>{p ? `${p.nombres} ${p.apellidos}` : `Persona ${c.empleadoId}`}</span>
                  {p?.estado === 'INACTIVO' && <Chip size="small" label="Inactivo" sx={{ height: 20 }} />}
                </Stack>
              </TableCell>
              <TableCell align="right">{c.capacidad}</TableCell>
              <TableCell align="right">{decimal(c.cuotaEsperada)}</TableCell>
              <TableCell align="right">{decimal(c.deficitPrevio)}</TableCell>
              <TableCell align="right" sx={{ fontWeight: 700 }}>{c.asignados}</TableCell>
              <TableCell align="right"><Desviacion d={c.desviacion} /></TableCell>
            </TableRow>
          )
        })}
      </TableBody>
    </Table>
  )
}

/** P07 · Generación automática equitativa (F8): propuesta editable, publicación e historial. */
export function Calendario({ perfil }: { perfil: Perfil }) {
  const { data: equipos } = useEquipos()
  const { data: sucursales } = useSucursales()
  const activos = useMemo(() => (equipos ?? []).filter((e) => e.estado === 'ACTIVO'), [equipos])
  const [equipoId, setEquipoId] = useState<number | ''>('')
  const [periodo, setPeriodo] = useState(mesSiguiente())
  useEffect(() => {
    if (!equipoId && activos.length) setEquipoId(activos.find((e) => e.id === perfil.equipoId)?.id ?? activos[0].id)
  }, [activos, equipoId, perfil.equipoId])

  const { data: propuesta, isLoading: cargandoPropuesta } = usePropuesta(equipoId, periodo.anio, periodo.mes)
  const { data: calendario } = useCalendario(equipoId, periodo.anio, periodo.mes)
  const { data: historial } = useHistorialCalendario(equipoId, periodo.anio, periodo.mes, !!calendario)
  const { data: turnos } = useConfigTurnos(equipoId)
  const { data: integrantes } = useEmpleados({ equipoId: equipoId || undefined, tamano: 100 }, !!equipoId)
  const generar = useGenerarPropuesta()
  const publicar = usePublicarPropuesta()
  const descartar = useDescartarPropuesta()
  const avisar = useAvisar()
  const [editando, setEditando] = useState<DetallePropuesta | null>(null)
  const [reasignando, setReasignando] = useState<AsignacionCalendario | null>(null)

  const personas = useMemo(() => new Map((integrantes?.contenido ?? []).map((e) => [e.id, e])), [integrantes])
  const turno = useMemo(() => new Map((turnos ?? []).map((t) => [t.id, t])), [turnos])
  const editable = propuesta?.estado === 'GENERADA' || propuesta?.estado === 'AJUSTADA'
  const opcionesMes = useMemo(() => {
    const hoy = new Date()
    return Array.from({ length: 6 }, (_, i) => {
      const d = new Date(hoy.getFullYear(), hoy.getMonth() + i, 1)
      return { anio: d.getFullYear(), mes: d.getMonth() + 1 }
    })
  }, [])

  const filas = useMemo(() => {
    if (propuesta && propuesta.estado !== 'DESCARTADA' && (editable || !calendario)) {
      return agrupar(propuesta.detalles.map((d) => ({ ...d, detalle: d })),
        propuesta.excepciones.filter((x) => x.tipo === 'COBERTURA_INCOMPLETA'))
    }
    return calendario ? paraCalendario(calendario.asignaciones) : []
  }, [propuesta, calendario, editable])

  const nombre = (id: number) => {
    const p = personas.get(id)
    return p ? `${p.nombres} ${p.apellidos.split(' ')[0]}` : `Persona ${id}`
  }
  const accionGenerar = () => equipoId && generar.mutate({ equipoId, ...periodo }, {
    onSuccess: (p) => avisar(p.cumpleCriterio ? `Propuesta generada en ${p.duracionMs ?? 0} ms y cumple el criterio de equidad`
      : 'Propuesta generada con excepciones: revisa la tabla de equidad', p.cumpleCriterio ? 'success' : 'info'),
    onError: (e) => avisar(e.message, 'error'),
  })
  const liberados = (calendario?.asignaciones ?? []).filter((a) => a.estado === 'LIBERADO')
  const equipo = activos.find((e) => e.id === equipoId)
  const nombreMes = `${meses[periodo.mes - 1]} de ${periodo.anio}`

  return (
    <>
      <Encabezado titulo="Calendario y propuesta" subtitulo="Generación automática equitativa del mes, ajuste manual y publicación"
        acciones={equipo && (
          <>
            {editable && <Button color="inherit" disabled={descartar.isPending} onClick={() => propuesta && descartar.mutate(propuesta.id, { onSuccess: () => avisar('Propuesta descartada') })}>Descartar</Button>}
            <Button variant={editable ? 'outlined' : 'contained'} startIcon={<AutoFixIcon />} disabled={generar.isPending} onClick={accionGenerar}>
              {generar.isPending ? 'Generando…' : propuesta && propuesta.estado !== 'DESCARTADA' ? (calendario ? 'Generar nueva versión' : 'Volver a generar') : 'Generar propuesta'}
            </Button>
            {editable && (
              <Button variant="contained" startIcon={<PublishIcon />} disabled={publicar.isPending}
                onClick={() => propuesta && publicar.mutate(propuesta.id, {
                  onSuccess: () => avisar(`Calendario de ${nombreMes} publicado`), onError: (e) => avisar(e.message, 'error'),
                })}>{publicar.isPending ? 'Publicando…' : 'Publicar'}</Button>
            )}
          </>
        )} />

      <Paper sx={{ p: 2, mb: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField select label="Equipo" value={equipoId} onChange={(e) => setEquipoId(Number(e.target.value))} sx={{ maxWidth: 420 }}>
            {activos.map((e) => <MenuItem key={e.id} value={e.id}>{e.nombre} · {sucursales?.find((s) => s.id === e.sucursalId)?.nombre}</MenuItem>)}
          </TextField>
          <TextField select label="Mes" value={`${periodo.anio}-${periodo.mes}`} sx={{ maxWidth: 240 }}
            onChange={(e) => { const [a, m] = e.target.value.split('-').map(Number); setPeriodo({ anio: a, mes: m }) }}>
            {opcionesMes.map((o) => <MenuItem key={`${o.anio}-${o.mes}`} value={`${o.anio}-${o.mes}`}>{meses[o.mes - 1]} {o.anio}</MenuItem>)}
          </TextField>
        </Stack>
      </Paper>

      {calendario && (
        <Alert severity="success" icon={<CheckIcon />} sx={{ mb: 2 }}>
          {nombreMes} está publicado (versión {calendario.version}, {fechaHora(calendario.publicadoEn)}).
          {editable && ' Hay una propuesta nueva sin publicar: al publicarla se crea la versión siguiente.'}
        </Alert>
      )}
      {!!liberados.length && (
        <Alert severity="warning" sx={{ mb: 2 }} data-testid="turnos-por-reasignar">
          <Typography sx={{ fontWeight: 600, mb: 0.5 }}>
            {liberados.length === 1 ? 'Hay 1 turno liberado' : `Hay ${liberados.length} turnos liberados`} por un traslado o una desactivación
          </Typography>
          <Stack spacing={0.5}>
            {liberados.map((a) => (
              <Stack key={a.id} direction="row" spacing={1} alignItems="center" useFlexGap flexWrap="wrap">
                <Typography variant="body2"><b>{fechaCorta(a.fecha)}</b> · {a.turno} {a.horaInicio}–{a.horaFin} (era de {nombre(a.empleadoId)})</Typography>
                {a.fecha >= hoyIso() && <Button size="small" variant="outlined" onClick={() => setReasignando(a)}>Asignar</Button>}
              </Stack>
            ))}
          </Stack>
        </Alert>
      )}
      {cargandoPropuesta && <Skeleton height={260} />}

      {propuesta && propuesta.estado !== 'DESCARTADA' && (
        <>
          <Stack direction="row" spacing={2} useFlexGap flexWrap="wrap" sx={{ mb: 2 }}>
            <Kpi icono={<FunctionsIcon fontSize="small" />} titulo="Turnos-persona (T)" valor={propuesta.totalTurnosPersona} detalle={`Σc = ${propuesta.sumaCapacidad} turnos disponibles`} />
            <Kpi icono={<TimelineIcon fontSize="small" />} titulo="Desviación máxima" valor={decimal(propuesta.desviacionMaxima)} detalle="meta: 1 turno o menos" />
            <Kpi icono={<WarningIcon fontSize="small" />} titulo="Excepciones" valor={`${decimal(propuesta.pctExcepciones, 1)} %`} detalle="meta: 5 % o menos" />
            <Kpi icono={<EventBusyIcon fontSize="small" />} titulo="Omitidos por feriado" valor={propuesta.turnosOmitidos} detalle="feriados y días especiales" />
            <Kpi icono={<SpeedIcon fontSize="small" />} titulo="Tiempo de cálculo" valor={`${propuesta.duracionMs ?? 0} ms`} detalle="meta: menos de 10 s" />
          </Stack>
          <Alert severity={propuesta.cumpleCriterio ? 'success' : 'warning'} sx={{ mb: 2 }}>
            {propuesta.cumpleCriterio ? 'La propuesta cumple el criterio de equidad: nadie se desvía más de 1 turno de su cuota.'
              : 'La propuesta tiene desviaciones mayores a 1 turno o más de 5 % de excepciones; revisa las causas abajo.'}
            {' '}Estado: <b>{propuesta.estado === 'AJUSTADA' ? 'ajustada a mano' : propuesta.estado.toLowerCase()}</b>.
          </Alert>
        </>
      )}

      <Stack direction={{ xs: 'column', lg: 'row' }} spacing={2} alignItems="flex-start">
        <Paper sx={{ flex: 3, width: '100%' }}>
          <Typography variant="h6" sx={{ px: 2.5, pt: 2 }}>{nombreMes}</Typography>
          {!filas.length && !cargandoPropuesta && (
            <Vacio texto={turnos && !turnos.length ? 'El equipo no tiene turnos configurados. Créalos en Configuración de turnos.'
              : 'Aún no hay propuesta para este mes.'}
              accion={turnos?.length ? <Button variant="outlined" startIcon={<AutoFixIcon />} onClick={accionGenerar}>Generar propuesta</Button> : undefined} />
          )}
          {!!filas.length && (
            <Table size="small">
              <TableHead><TableRow><TableCell>Fecha</TableCell><TableCell>Turno</TableCell><TableCell>Personas</TableCell></TableRow></TableHead>
              <TableBody>
                {filas.map((f) => {
                  const t = turno.get(f.configTurnoId)
                  return (
                    <TableRow key={f.clave}>
                      <TableCell sx={{ whiteSpace: 'nowrap', fontWeight: 600 }}>{fechaCorta(f.fecha)}</TableCell>
                      <TableCell>{t?.nombre ?? 'Turno'}<Typography variant="caption" display="block" color="text.secondary">{t ? `${t.horaInicio}–${t.horaFin}` : ''}</Typography></TableCell>
                      <TableCell>
                        <Stack direction="row" spacing={1} useFlexGap flexWrap="wrap">
                          {f.personas.map((p) => {
                            const editado = p.detalle?.editadoManual
                            const chip = (
                              <Chip key={p.empleadoId} label={nombre(p.empleadoId)} variant={editado ? 'outlined' : 'filled'}
                                icon={editado ? <EditIcon /> : p.excepcion ? <WarningIcon /> : undefined}
                                onClick={editable && p.detalle ? () => setEditando(p.detalle!) : undefined}
                                sx={{ bgcolor: editado ? undefined : p.excepcion ? '#fef3c7' : '#ccfbf1', color: '#0f172a' }} />
                            )
                            const ayuda = editado ? `Cambio manual (antes: ${nombre(p.detalle!.empleadoOriginalId!)})` : p.motivo ?? (editable ? 'Clic para cambiar a la persona' : '')
                            return ayuda ? <Tooltip key={p.empleadoId} title={ayuda}>{chip}</Tooltip> : chip
                          })}
                          {f.faltan > 0 && <Chip label={`Faltan ${f.faltan}`} sx={{ bgcolor: '#fee2e2', color: '#991b1b' }} />}
                        </Stack>
                      </TableCell>
                    </TableRow>
                  )
                })}
              </TableBody>
            </Table>
          )}
        </Paper>

        {propuesta && propuesta.estado !== 'DESCARTADA' && (
          <Stack spacing={2} sx={{ flex: 2, width: '100%' }}>
            <Paper>
              <Typography variant="h6" sx={{ px: 2.5, pt: 2 }}>Equidad del mes</Typography>
              <Typography variant="caption" color="text.secondary" sx={{ px: 2.5, display: 'block' }}>
                Cuota proporcional a la disponibilidad: e = T × c / Σc. La desviación acumula los meses anteriores.
              </Typography>
              <TablaEquidad cuotas={propuesta.cuotas} personas={personas} />
            </Paper>
            {!!propuesta.excepciones.length && (
              <Paper sx={{ p: 2 }}>
                <Typography variant="h6" sx={{ mb: 1 }}>Excepciones con su causa</Typography>
                {propuesta.excepciones.map((x, i) => (
                  <Typography key={i} variant="body2" sx={{ mb: 0.5 }}>
                    <b>{fechaCorta(x.fecha)}</b> · {turno.get(x.configTurnoId)?.nombre ?? 'Turno'}: {x.motivo}{x.empleadoId ? ` (${nombre(x.empleadoId)})` : ''}
                  </Typography>
                ))}
              </Paper>
            )}
          </Stack>
        )}
      </Stack>

      {!!historial?.length && (
        <Paper sx={{ mt: 2 }}>
          <Typography variant="h6" sx={{ px: 2.5, pt: 2 }}>Historial de cambios</Typography>
          <Table size="small">
            <TableHead><TableRow><TableCell>Fecha y hora</TableCell><TableCell>Cambio</TableCell><TableCell>Detalle</TableCell></TableRow></TableHead>
            <TableBody>
              {historial.map((h) => {
                const antes = h.valorAnterior ? JSON.parse(h.valorAnterior) : null
                const despues = h.valorNuevo ? JSON.parse(h.valorNuevo) : null
                return (
                  <TableRow key={h.id}>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{fechaHora(h.realizadoEn)}</TableCell>
                    <TableCell>{tipoCambio[h.tipoCambio] ?? h.tipoCambio}</TableCell>
                    <TableCell>{h.tipoCambio === 'PUBLICACION' ? `Versión ${despues?.version} con ${despues?.asignaciones} asignaciones`
                      : h.tipoCambio === 'LIBERACION' ? `${nombre(antes?.empleadoId)} · ${despues?.motivo ?? ''}`
                      : h.tipoCambio === 'REASIGNACION' ? `Ahora lo cubre ${nombre(despues?.empleadoId)}`
                      : antes && despues ? `${nombre(antes.empleadoId)} → ${nombre(despues.empleadoId)}` : '—'}</TableCell>
                  </TableRow>
                )
              })}
            </TableBody>
          </Table>
        </Paper>
      )}
      <Box sx={{ height: 8 }} />
      <ReasignarDialogo asignacion={reasignando} personas={personas} alCerrar={() => setReasignando(null)}
        nombreTurno={reasignando ? `${reasignando.turno} ${reasignando.horaInicio}–${reasignando.horaFin}` : ''} />
      {propuesta && <CambiarPersonaDialogo propuesta={propuesta} detalle={editando} personas={personas} alCerrar={() => setEditando(null)} />}
    </>
  )
}
