import AddIcon from '@mui/icons-material/Add'
import EditIcon from '@mui/icons-material/EditOutlined'
import EventBusyIcon from '@mui/icons-material/EventBusyOutlined'
import WarningIcon from '@mui/icons-material/WarningAmberOutlined'
import {
  Alert, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, MenuItem, Paper, Skeleton, Stack,
  Table, TableBody, TableCell, TableHead, TableRow, TextField, Tooltip, Typography,
} from '@mui/material'
import { useEffect, useMemo, useState } from 'react'
import { ErrorApi } from '../api/cliente'
import { useConfigTurnos, useEquipos, useEstadoTurno, useFinalizarTurno, useGuardarTurno, useSucursales } from '../api/hooks'
import type { ConfigTurno, ConfigTurnoForm, Equipo, Perfil } from '../api/tipos'
import { Encabezado, Vacio } from '../componentes/Comunes'
import { useAvisar } from '../componentes/Notificador'
import { PanelLateral } from '../componentes/PanelLateral'
import { diasSemana, fecha, hoyIso } from '../util/formato'
import { useErroresFormulario } from '../util/erroresFormulario'

const vacio = (equipoId: number): ConfigTurnoForm => ({
  equipoId, nombre: '', diaSemana: 5, horaInicio: '18:00', horaFin: '22:00', personasRequeridas: 2,
  vigenteDesde: hoyIso(), vigenteHasta: null,
})

/** Validaciones del formulario, las mismas que aplica la API (CP-26). */
export function validarTurno(f: ConfigTurnoForm): Record<string, string> {
  const e: Record<string, string> = {}
  if (!f.nombre.trim()) e.nombre = 'El nombre es obligatorio'
  if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(f.horaInicio)) e.horaInicio = 'Usa el formato HH:MM'
  if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(f.horaFin)) e.horaFin = 'Usa el formato HH:MM'
  if (f.horaInicio === f.horaFin) e.horaFin = 'Debe ser distinta de la hora de inicio'
  if (!Number.isInteger(f.personasRequeridas) || f.personasRequeridas < 1 || f.personasRequeridas > 20) {
    e.personasRequeridas = 'Debe ser entre 1 y 20 personas'
  }
  if (!f.vigenteDesde) e.vigenteDesde = 'Indica desde cuándo aplica'
  if (f.vigenteHasta && f.vigenteHasta < f.vigenteDesde) e.vigenteHasta = 'No puede ser anterior al inicio'
  return e
}

function TurnoPanel({ abierto, turno, equipo, alCerrar }: { abierto: boolean; turno: ConfigTurno | null; equipo: Equipo | undefined; alCerrar: () => void }) {
  const guardar = useGuardarTurno()
  const avisar = useAvisar()
  const [f, setF] = useState<ConfigTurnoForm>(vacio(0))
  const { errores, setErrores, error, setError } = useErroresFormulario(f)
  useEffect(() => {
    if (!abierto || !equipo) return
    setF(turno ? { equipoId: turno.equipoId, nombre: turno.nombre, diaSemana: turno.diaSemana, horaInicio: turno.horaInicio,
      horaFin: turno.horaFin, personasRequeridas: turno.personasRequeridas, vigenteDesde: turno.vigenteDesde,
      vigenteHasta: turno.vigenteHasta } : vacio(equipo.id))
    setErrores({}); setError(null)
  }, [abierto, turno, equipo])
  const campo = (k: keyof ConfigTurnoForm) => ({ error: !!errores[k], helperText: errores[k] })
  return (
    <PanelLateral abierto={abierto} titulo={turno ? `Editar ${turno.nombre}` : 'Nuevo turno'}
      subtitulo={equipo ? `Equipo ${equipo.nombre} · los campos con * son obligatorios` : undefined}
      error={error} guardando={guardar.isPending} textoGuardar="Guardar turno" alCerrar={alCerrar}
      alGuardar={() => {
        const v = validarTurno(f)
        setErrores(v)
        if (Object.keys(v).length) return
        guardar.mutate({ id: turno?.id, datos: { ...f, nombre: f.nombre.trim(), vigenteHasta: f.vigenteHasta || null } }, {
          onSuccess: (t) => {
            avisar(t.fueraDeHorario ? 'Turno guardado. Ojo: queda fuera del horario de la sucursal' : 'Turno guardado',
              t.fueraDeHorario ? 'info' : 'success')
            alCerrar()
          },
          onError: (e) => { setError(e.message); if (e instanceof ErrorApi) setErrores(e.campos) },
        })
      }}>
      <TextField label="Nombre del turno" required value={f.nombre} placeholder="Viernes tarde"
        onChange={(e) => setF({ ...f, nombre: e.target.value })} {...campo('nombre')} />
      <TextField select label="Día de la semana" required value={f.diaSemana} onChange={(e) => setF({ ...f, diaSemana: Number(e.target.value) })}>
        {diasSemana.map((d, i) => <MenuItem key={d} value={i + 1}>{d}</MenuItem>)}
      </TextField>
      <Stack direction="row" spacing={2}>
        <TextField label="Hora de inicio" type="time" required value={f.horaInicio} onChange={(e) => setF({ ...f, horaInicio: e.target.value })}
          slotProps={{ inputLabel: { shrink: true } }} {...campo('horaInicio')} />
        <TextField label="Hora de término" type="time" required value={f.horaFin} onChange={(e) => setF({ ...f, horaFin: e.target.value })}
          slotProps={{ inputLabel: { shrink: true } }} {...campo('horaFin')} />
      </Stack>
      <TextField label="Personas por turno" type="number" required value={f.personasRequeridas}
        onChange={(e) => setF({ ...f, personasRequeridas: Number(e.target.value) })}
        slotProps={{ htmlInput: { min: 1, max: 20, step: 1 } }}
        {...campo('personasRequeridas')} helperText={errores.personasRequeridas ?? 'Entre 1 y 20'} />
      <Stack direction="row" spacing={2}>
        <TextField label="Vigente desde" type="date" required value={f.vigenteDesde} onChange={(e) => setF({ ...f, vigenteDesde: e.target.value })}
          slotProps={{ inputLabel: { shrink: true } }} {...campo('vigenteDesde')} />
        <TextField label="Vigente hasta" type="date" value={f.vigenteHasta ?? ''} onChange={(e) => setF({ ...f, vigenteHasta: e.target.value || null })}
          slotProps={{ inputLabel: { shrink: true } }} {...campo('vigenteHasta')} helperText={errores.vigenteHasta ?? 'Vacío = sin término'} />
      </Stack>
      <Alert severity="info">Si el horario sale del horario de la sucursal, el turno se guarda igual con la marca «Fuera de horario».
        Los feriados y días especiales no generan turnos.</Alert>
    </PanelLateral>
  )
}

function FinalizarDialogo({ turno, alCerrar }: { turno: ConfigTurno | null; alCerrar: () => void }) {
  const finalizar = useFinalizarTurno()
  const avisar = useAvisar()
  const [hasta, setHasta] = useState(hoyIso())
  const [error, setError] = useState<string | null>(null)
  useEffect(() => { setHasta(hoyIso()); setError(null) }, [turno])
  return (
    <Dialog open={!!turno} onClose={alCerrar} fullWidth maxWidth="xs">
      <DialogTitle>Terminar vigencia de {turno?.nombre}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          {error && <Alert severity="error">{error}</Alert>}
          <Typography variant="body2" color="text.secondary">Un turno que ya está en un calendario publicado no se edita, para no cambiar el pasado.
            Termina su vigencia y crea uno nuevo con el cambio.</Typography>
          <TextField label="Último día de vigencia" type="date" value={hasta} onChange={(e) => setHasta(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={alCerrar}>Cancelar</Button>
        <Button variant="contained" disabled={finalizar.isPending} onClick={() => turno && finalizar.mutate({ id: turno.id, vigenteHasta: hasta }, {
          onSuccess: () => { avisar('Vigencia actualizada'); alCerrar() }, onError: (e) => setError(e.message),
        })}>Guardar</Button>
      </DialogActions>
    </Dialog>
  )
}

/** P06 · Configuración de turnos por equipo (F5). */
export function Turnos({ perfil }: { perfil: Perfil }) {
  const { data: equipos } = useEquipos()
  const { data: sucursales } = useSucursales()
  const activos = useMemo(() => (equipos ?? []).filter((e) => e.estado === 'ACTIVO'), [equipos])
  const [equipoId, setEquipoId] = useState<number | ''>('')
  useEffect(() => {
    if (!equipoId && activos.length) setEquipoId(activos.find((e) => e.id === perfil.equipoId)?.id ?? activos[0].id)
  }, [activos, equipoId, perfil.equipoId])
  const equipo = activos.find((e) => e.id === equipoId)
  const sucursal = sucursales?.find((s) => s.id === equipo?.sucursalId)
  const { data: turnos, isLoading } = useConfigTurnos(equipoId)
  const estado = useEstadoTurno()
  const avisar = useAvisar()
  const [panel, setPanel] = useState<{ abierto: boolean; turno: ConfigTurno | null }>({ abierto: false, turno: null })
  const [finalizar, setFinalizar] = useState<ConfigTurno | null>(null)
  const nombreSucursal = (id: number) => sucursales?.find((s) => s.id === id)?.nombre ?? ''

  return (
    <>
      <Encabezado titulo="Configuración de turnos" subtitulo="Día, horario y personas por turno de cada equipo"
        acciones={equipo && <Button variant="contained" startIcon={<AddIcon />} onClick={() => setPanel({ abierto: true, turno: null })}>Nuevo turno</Button>} />
      <Paper sx={{ p: 2, mb: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} alignItems={{ sm: 'center' }}>
          <TextField select label="Equipo" value={equipoId} onChange={(e) => setEquipoId(Number(e.target.value))} sx={{ maxWidth: 420 }}>
            {activos.map((e) => <MenuItem key={e.id} value={e.id}>{e.nombre} · {nombreSucursal(e.sucursalId)}</MenuItem>)}
          </TextField>
          {sucursal && <Typography variant="body2" color="text.secondary">Horario de {sucursal.nombre}: {sucursal.horaApertura} a {sucursal.horaCierre}</Typography>}
        </Stack>
      </Paper>
      <Paper>
        {isLoading && <Skeleton height={200} />}
        {!isLoading && !turnos?.length && <Vacio texto="Este equipo aún no tiene turnos configurados." accion={equipo &&
          <Button variant="outlined" startIcon={<AddIcon />} onClick={() => setPanel({ abierto: true, turno: null })}>Crear el primer turno</Button>} />}
        {!!turnos?.length && (
          <Table>
            <TableHead><TableRow><TableCell>Turno</TableCell><TableCell>Día</TableCell><TableCell>Horario</TableCell>
              <TableCell align="center">Personas</TableCell><TableCell>Vigencia</TableCell><TableCell>Estado</TableCell><TableCell /></TableRow></TableHead>
            <TableBody>
              {turnos.map((t) => (
                <TableRow key={t.id} hover sx={{ opacity: t.activo ? 1 : 0.6 }}>
                  <TableCell sx={{ fontWeight: 600 }}>{t.nombre}</TableCell>
                  <TableCell>{diasSemana[t.diaSemana - 1]}</TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={1} alignItems="center">
                      <span>{t.horaInicio} – {t.horaFin}</span>
                      {t.fueraDeHorario && (
                        <Tooltip title={`La sucursal atiende de ${sucursal?.horaApertura ?? ''} a ${sucursal?.horaCierre ?? ''}`}>
                          <Chip size="small" icon={<WarningIcon />} label="Fuera de horario" sx={{ bgcolor: '#fef3c7', color: '#92400e', height: 22 }} />
                        </Tooltip>
                      )}
                    </Stack>
                  </TableCell>
                  <TableCell align="center">{t.personasRequeridas}</TableCell>
                  <TableCell>desde {fecha(t.vigenteDesde)}{t.vigenteHasta ? ` hasta ${fecha(t.vigenteHasta)}` : ''}</TableCell>
                  <TableCell><Chip size="small" label={t.activo ? 'Activo' : 'Inactivo'}
                    sx={{ bgcolor: t.activo ? '#dcfce7' : '#f1f5f9', color: t.activo ? '#15803d' : '#475569', height: 22 }} /></TableCell>
                  <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                    <Tooltip title="Editar"><IconButton onClick={() => setPanel({ abierto: true, turno: t })}><EditIcon fontSize="small" /></IconButton></Tooltip>
                    <Tooltip title="Terminar vigencia"><IconButton onClick={() => setFinalizar(t)}><EventBusyIcon fontSize="small" /></IconButton></Tooltip>
                    <Button size="small" color={t.activo ? 'error' : 'primary'} onClick={() => estado.mutate({ id: t.id, activo: !t.activo }, {
                      onSuccess: () => avisar(t.activo ? 'Turno desactivado' : 'Turno activado'), onError: (e) => avisar(e.message, 'error'),
                    })}>{t.activo ? 'Desactivar' : 'Activar'}</Button>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        )}
      </Paper>
      <TurnoPanel abierto={panel.abierto} turno={panel.turno} equipo={equipo} alCerrar={() => setPanel({ abierto: false, turno: null })} />
      <FinalizarDialogo turno={finalizar} alCerrar={() => setFinalizar(null)} />
    </>
  )
}
