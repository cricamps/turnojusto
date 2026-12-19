import AddIcon from '@mui/icons-material/Add'
import CheckIcon from '@mui/icons-material/CheckCircleOutline'
import CloseIcon from '@mui/icons-material/HighlightOff'
import HourglassIcon from '@mui/icons-material/HourglassEmpty'
import RemoveIcon from '@mui/icons-material/RemoveCircleOutline'
import SwapIcon from '@mui/icons-material/SwapHoriz'
import {
  Alert, Autocomplete, Badge, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Paper,
  Skeleton, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material'
import { useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ErrorApi } from '../api/cliente'
import {
  useCancelarReemplazo, useDecidirReemplazo, useDirectorio, useMisTurnos, useNoDisponibles, useReemplazos, useSolicitarReemplazo,
  useSucursales,
} from '../api/hooks'
import type { MiTurno, Perfil, PersonaDirectorio, Reemplazo } from '../api/tipos'
import { AvatarPersona, Encabezado, Vacio } from '../componentes/Comunes'
import { useAvisar } from '../componentes/Notificador'
import { fechaCorta, fechaHora, hoyIso } from '../util/formato'
import { colorEstadoReemplazo, nombreEstadoReemplazo, pasosAprobacion, reemplazantesPosibles, turnosCedibles } from '../util/reemplazos'

/**
 * F10 · Reemplazos con doble aprobación. Cualquier persona pide que un compañero cubra uno de sus
 * turnos publicados; el coordinador de la sucursal del turno acepta y, si el reemplazante es de
 * otra sucursal, además lo autoriza el coordinador de esa sucursal.
 */
export function Reemplazos({ perfil }: { perfil: Perfil }) {
  const decide = perfil.rol !== 'EMPLEADO'
  const [pestana, setPestana] = useState(decide ? 'bandeja' : 'mias')
  const [params, setParams] = useSearchParams()
  const [pidiendo, setPidiendo] = useState<number | null | undefined>(
    params.get('asignacion') ? Number(params.get('asignacion')) : undefined)
  const bandeja = useReemplazos(true)
  const todas = useReemplazos(false)
  const { data: directorio = [] } = useDirectorio()
  const { data: sucursales = [] } = useSucursales()
  const nombre = useMemo(() => {
    const m = new Map(directorio.map((p) => [p.id, p.nombre]))
    return (id: number | null) => (id == null ? '—' : m.get(id) ?? `Persona ${id}`)
  }, [directorio])
  const sucursal = useMemo(() => {
    const m = new Map(sucursales.map((s) => [s.id, s.nombre]))
    return (id: number) => m.get(id) ?? `Sucursal ${id}`
  }, [sucursales])

  const lista = pestana === 'bandeja' ? bandeja.data
    : pestana === 'mias' ? todas.data?.filter((r) => r.solicitanteId === perfil.empleadoId || r.reemplazanteId === perfil.empleadoId)
      : todas.data
  const cargando = pestana === 'bandeja' ? bandeja.isLoading : todas.isLoading

  return (
    <>
      <Encabezado titulo="Reemplazos"
        subtitulo={decide ? 'Solicitudes por decidir y trazabilidad de quién cubrió cada turno'
          : 'Pide que un compañero cubra un turno y sigue su aprobación'}
        acciones={<Button variant="contained" startIcon={<AddIcon />} onClick={() => setPidiendo(null)}>Pedir reemplazo</Button>} />

      <Tabs value={pestana} onChange={(_, v) => setPestana(v)} sx={{ mb: 2 }}>
        {decide && <Tab value="bandeja" label={
          <Badge color="warning" badgeContent={bandeja.data?.length ?? 0} sx={{ pr: 1.5 }}>Por decidir</Badge>} />}
        <Tab value="mias" label="Mis solicitudes" />
        {decide && <Tab value="todas" label={perfil.rol === 'ADMINISTRADOR' ? 'Toda la empresa' : 'Mi sucursal'} />}
      </Tabs>

      {cargando && <Skeleton height={180} />}
      {!cargando && !lista?.length && (
        <Paper><Vacio texto={pestana === 'bandeja' ? 'No tienes solicitudes pendientes de tu decisión.'
          : 'No hay solicitudes de reemplazo.'} /></Paper>
      )}
      <Stack spacing={1.5}>
        {lista?.map((r) => <TarjetaReemplazo key={r.id} r={r} perfil={perfil} nombre={nombre} sucursal={sucursal} />)}
      </Stack>

      {pidiendo !== undefined && (
        <DialogoSolicitud perfil={perfil} directorio={directorio} sucursal={sucursal} asignacionInicial={pidiendo}
          abiertas={(todas.data ?? []).filter((r) => r.estado === 'SOLICITADO' || r.estado === 'APROBACION_PARCIAL')
            .map((r) => r.asignacionId)}
          alCerrar={() => {
            setPidiendo(undefined)
            if (params.has('asignacion')) { params.delete('asignacion'); setParams(params, { replace: true }) }
          }}
          alCrear={() => { setPestana('mias'); void todas.refetch(); void bandeja.refetch() }} />
      )}
    </>
  )
}

function TarjetaReemplazo({ r, perfil, nombre, sucursal }: {
  r: Reemplazo; perfil: Perfil; nombre: (id: number | null) => string; sucursal: (id: number) => string
}) {
  const avisar = useAvisar()
  const decidir = useDecidirReemplazo()
  const cancelar = useCancelarReemplazo()
  const [rechazando, setRechazando] = useState(false)
  const [comentario, setComentario] = useState('')
  const color = colorEstadoReemplazo[r.estado]
  const soyYo = (id: number) => (id === perfil.empleadoId ? ' (tú)' : '')

  const aprobar = () => decidir.mutate({ id: r.id, aprueba: true, version: r.version }, {
    onSuccess: (x) => avisar(x.estado === 'APROBADO' ? 'Reemplazo aprobado: el turno quedó con quien lo cubre.'
      : 'Aprobaste tu parte; falta la otra sucursal.'),
    onError: (e) => avisar(e.message, 'error'),
  })
  const rechazar = () => decidir.mutate({ id: r.id, aprueba: false, comentario, version: r.version }, {
    onSuccess: () => { setRechazando(false); avisar('Solicitud rechazada; el turno queda con quien lo pidió.') },
    onError: (e) => avisar(e.message, 'error'),
  })

  return (
    <Paper sx={{ p: 2, borderLeft: `4px solid ${color.fg}` }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} alignItems={{ md: 'center' }}>
        <Box sx={{ minWidth: 170 }}>
          <Typography sx={{ fontWeight: 700 }}>{fechaCorta(r.fecha)}</Typography>
          <Typography variant="body2" color="text.secondary">{r.turno} · {r.horaInicio}–{r.horaFin}</Typography>
          <Typography variant="caption" color="text.secondary">{sucursal(r.sucursalId)}</Typography>
        </Box>
        <Stack direction="row" spacing={1} alignItems="center" sx={{ flex: 1, minWidth: 0, flexWrap: 'wrap', rowGap: 1 }}>
          <AvatarPersona nombre={nombre(r.solicitanteId)} />
          <Typography variant="body2">{nombre(r.solicitanteId)}{soyYo(r.solicitanteId)}</Typography>
          <SwapIcon color="action" aria-label="cede a" />
          <AvatarPersona nombre={nombre(r.reemplazanteId)} />
          <Box>
            <Typography variant="body2">{nombre(r.reemplazanteId)}{soyYo(r.reemplazanteId)}</Typography>
            {r.tipo === 'ENTRE_SUCURSALES' && (
              <Typography variant="caption" color="text.secondary">de {sucursal(r.sucursalReemplazanteId)}</Typography>
            )}
          </Box>
        </Stack>
        <Stack direction="row" spacing={1}>
          <Chip size="small" variant="outlined" label={r.tipo === 'INTERNO' ? 'Interno' : 'Entre sucursales'} />
          <Chip size="small" label={nombreEstadoReemplazo[r.estado]} sx={{ bgcolor: color.bg, color: color.fg, fontWeight: 600 }} />
        </Stack>
      </Stack>

      <Typography variant="body2" sx={{ mt: 1.5 }}><b>Motivo:</b> {r.motivo}</Typography>

      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mt: 1.5 }}>
        {pasosAprobacion(r).map((p) => (
          <Stack key={p.lado} direction="row" spacing={1} alignItems="flex-start" sx={{ flex: 1 }}>
            {p.estado === 'APROBADO' && <CheckIcon fontSize="small" sx={{ color: '#15803d' }} />}
            {p.estado === 'RECHAZADO' && <CloseIcon fontSize="small" sx={{ color: '#b91c1c' }} />}
            {p.estado === 'PENDIENTE' && <HourglassIcon fontSize="small" sx={{ color: '#92400e' }} />}
            {p.estado === 'NO_SE_PIDE' && <RemoveIcon fontSize="small" color="disabled" />}
            <Box>
              <Typography variant="body2" sx={{ fontWeight: 600 }}>{p.titulo}</Typography>
              <Typography variant="caption" color="text.secondary">
                {p.estado === 'PENDIENTE' && 'Pendiente'}
                {p.estado === 'NO_SE_PIDE' && 'Ya no se pide'}
                {(p.estado === 'APROBADO' || p.estado === 'RECHAZADO') &&
                  `${p.estado === 'APROBADO' ? 'Aprobó' : 'Rechazó'} ${nombre(p.coordinadorId)} · ${fechaHora(p.fecha)}`}
              </Typography>
              {p.comentario && <Typography variant="caption" display="block">«{p.comentario}»</Typography>}
            </Box>
          </Stack>
        ))}
      </Stack>

      {(r.puedoDecidir || r.puedoCancelar) && (
        <Stack direction="row" spacing={1} justifyContent="flex-end" sx={{ mt: 1.5 }}>
          {r.puedoCancelar && (
            <Button color="inherit" disabled={cancelar.isPending}
              onClick={() => cancelar.mutate(r.id, { onSuccess: () => avisar('Solicitud cancelada.'), onError: (e) => avisar(e.message, 'error') })}>
              Cancelar solicitud
            </Button>
          )}
          {r.puedoDecidir && (
            <>
              <Button color="error" variant="outlined" onClick={() => setRechazando(true)} disabled={decidir.isPending}>Rechazar</Button>
              <Button variant="contained" onClick={aprobar} disabled={decidir.isPending}>
                {r.puedoDecidir === 'ORIGEN' ? 'Autorizar salida' : 'Aprobar'}
              </Button>
            </>
          )}
        </Stack>
      )}

      <Dialog open={rechazando} onClose={() => setRechazando(false)} fullWidth maxWidth="sm">
        <DialogTitle>Rechazar reemplazo</DialogTitle>
        <DialogContent>
          <Typography variant="body2" sx={{ mb: 2 }}>
            El turno del {fechaCorta(r.fecha)} queda con {nombre(r.solicitanteId)}. Indica el motivo: se le informará.
          </Typography>
          <TextField autoFocus fullWidth multiline minRows={2} label="Motivo del rechazo" value={comentario}
            inputProps={{ maxLength: 300 }} onChange={(e) => setComentario(e.target.value)} />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setRechazando(false)}>Volver</Button>
          <Button color="error" variant="contained" disabled={!comentario.trim() || decidir.isPending} onClick={rechazar}>Rechazar</Button>
        </DialogActions>
      </Dialog>
    </Paper>
  )
}

function DialogoSolicitud({ perfil, directorio, sucursal, asignacionInicial, abiertas, alCerrar, alCrear }: {
  perfil: Perfil; directorio: PersonaDirectorio[]; sucursal: (id: number) => string; asignacionInicial: number | null
  abiertas: number[]; alCerrar: () => void; alCrear: () => void
}) {
  const avisar = useAvisar()
  const solicitar = useSolicitarReemplazo()
  const hoy = new Date()
  const siguiente = new Date(hoy.getFullYear(), hoy.getMonth() + 1, 1)
  const esteMes = useMisTurnos(hoy.getFullYear(), hoy.getMonth() + 1)
  const proximoMes = useMisTurnos(siguiente.getFullYear(), siguiente.getMonth() + 1)
  const turnos: MiTurno[] = useMemo(() => turnosCedibles([...(esteMes.data ?? []), ...(proximoMes.data ?? [])], hoyIso(), abiertas),
    [esteMes.data, proximoMes.data, abiertas])
  const [asignacionId, setAsignacionId] = useState<number | ''>(asignacionInicial ?? '')
  const [reemplazante, setReemplazante] = useState<PersonaDirectorio | null>(null)
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (asignacionId === '' && turnos.length === 1) setAsignacionId(turnos[0].asignacionId)
  }, [turnos, asignacionId])

  const turno = turnos.find((t) => t.asignacionId === asignacionId)
  // CP-30: no se ofrece a quien registró que no puede ese día
  const noDisponibles = useNoDisponibles(turno?.fecha ?? null)
  const fuera = useMemo(() => noDisponibles.data?.empleadoIds ?? [], [noDisponibles.data])
  const grupo = (p: PersonaDirectorio) => p.equipoId === perfil.equipoId && p.equipoId != null ? 'Mi equipo'
    : p.sucursalId === perfil.sucursalId ? 'Mi sucursal' : sucursal(p.sucursalId)
  // D-23: el Autocomplete agrupa solo opciones contiguas; ordenarlas por grupo evita repetir los encabezados.
  const opciones = useMemo(
    () => [...reemplazantesPosibles(directorio, perfil, fuera)].sort((a, b) => grupo(a).localeCompare(grupo(b), 'es')),
    [directorio, perfil, fuera, sucursal],
  )
  useEffect(() => {
    if (reemplazante && fuera.includes(reemplazante.id)) setReemplazante(null)
  }, [fuera, reemplazante])
  const entreSucursales = reemplazante && turno && reemplazante.sucursalId !== turno.sucursalId

  const enviar = () => {
    if (asignacionId === '' || !reemplazante) return
    setError(null)
    solicitar.mutate({ asignacionId, reemplazanteId: reemplazante.id, motivo: motivo.trim() }, {
      onSuccess: () => { avisar('Solicitud enviada a tu coordinador.'); alCrear(); alCerrar() },
      onError: (e) => setError(e instanceof ErrorApi ? e.message : 'No se pudo enviar la solicitud.'),
    })
  }

  const cargando = esteMes.isLoading || proximoMes.isLoading
  return (
    <Dialog open onClose={alCerrar} fullWidth maxWidth="sm">
      <DialogTitle>Pedir reemplazo</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          {!cargando && !turnos.length && (
            <Alert severity="info">No tienes turnos publicados próximos que puedas ceder (este mes y el siguiente).</Alert>
          )}
          <TextField select label="Turno que quieres ceder" value={asignacionId} disabled={!turnos.length}
            onChange={(e) => setAsignacionId(Number(e.target.value))}>
            {turnos.map((t) => (
              <MenuItem key={t.asignacionId} value={t.asignacionId}>{fechaCorta(t.fecha)} · {t.turno} · {t.horaInicio}–{t.horaFin}</MenuItem>
            ))}
          </TextField>
          <Autocomplete options={opciones} groupBy={grupo} value={reemplazante} onChange={(_, v) => setReemplazante(v)}
            getOptionLabel={(p) => p.nombre} isOptionEqualToValue={(a, b) => a.id === b.id}
            disabled={asignacionId === ''} noOptionsText="Nadie más está disponible ese día"
            renderInput={(p) => <TextField {...p} label="¿Quién te reemplaza?"
              helperText={asignacionId === '' ? 'Elige primero el turno' : 'Puede ser de otra sucursal. No aparecen quienes registraron que no pueden ese día.'} />} />
          {entreSucursales && (
            <Alert severity="warning">
              Es un reemplazo entre sucursales: deben aprobarlo el coordinador de tu sucursal y el de {sucursal(reemplazante!.sucursalId)}.
              Mientras falte una aprobación, el turno sigue siendo tuyo.
            </Alert>
          )}
          <TextField label="Motivo" value={motivo} multiline minRows={2} inputProps={{ maxLength: 200 }}
            onChange={(e) => setMotivo(e.target.value)} helperText={`${motivo.length}/200`} />
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={alCerrar}>Cancelar</Button>
        <Button variant="contained" onClick={enviar}
          disabled={asignacionId === '' || !reemplazante || !motivo.trim() || solicitar.isPending}>Enviar solicitud</Button>
      </DialogActions>
    </Dialog>
  )
}
