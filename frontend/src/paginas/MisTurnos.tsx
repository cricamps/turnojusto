import AccessTimeIcon from '@mui/icons-material/AccessTime'
import SwapHorizIcon from '@mui/icons-material/SwapHoriz'
import { Alert, Box, Button, Chip, MenuItem, Paper, Skeleton, Stack, TextField, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { useMemo, useState } from 'react'
import { useMisTurnos } from '../api/hooks'
import type { MiTurno } from '../api/tipos'
import { Encabezado, Vacio } from '../componentes/Comunes'
import { fecha, hoyIso, meses } from '../util/formato'

const DIAS = ['DOM', 'LUN', 'MAR', 'MIÉ', 'JUE', 'VIE', 'SÁB']

/** Horas entre "09:00" y "14:00" (un turno que cruza la medianoche suma 24 h). */
export function horasTurno(inicio: string | null, fin: string | null): number {
  if (!inicio || !fin) return 0
  const [hi, mi] = inicio.split(':').map(Number)
  const [hf, mf] = fin.split(':').map(Number)
  let minutos = hf * 60 + mf - (hi * 60 + mi)
  if (minutos <= 0) minutos += 24 * 60
  return minutos / 60
}

/** ¿El turno lo trabaja la persona? (no cuenta los que cubre otra por un reemplazo). */
export const loTrabajo = (t: MiTurno) => t.cubroUnReemplazo || t.estado === 'ASIGNADO'

/** Resumen del mes para el encabezado de Mis turnos (CP-11). */
export function resumenMes(turnos: MiTurno[], hoy: string) {
  const mios = turnos.filter(loTrabajo)
  return {
    turnos: mios.length,
    horas: mios.reduce((a, t) => a + horasTurno(t.horaInicio, t.horaFin), 0),
    pendientes: mios.filter((t) => t.fecha >= hoy).length,
    proximo: mios.find((t) => t.fecha >= hoy),
  }
}

/** Días que faltan desde hoy hasta la fecha (0 = hoy). */
export function diasHasta(iso: string, hoy: string): number {
  const ms = Date.parse(`${iso}T00:00:00Z`) - Date.parse(`${hoy}T00:00:00Z`)
  return Math.round(ms / 86400000)
}

const cuando = (dias: number) => (dias === 0 ? 'hoy' : dias === 1 ? 'mañana' : `en ${dias} días`)

/**
 * F9 · Mis turnos: calendario publicado de la persona, pensado primero para el celular
 * (CP-11: legible en 360 px de ancho, sin desplazamiento horizontal y con el próximo turno destacado).
 */
export function MisTurnos() {
  const hoy = hoyIso()
  const ahora = new Date()
  const [periodo, setPeriodo] = useState({ anio: ahora.getFullYear(), mes: ahora.getMonth() + 1 })
  const { data: turnos, isLoading } = useMisTurnos(periodo.anio, periodo.mes)
  const opciones = useMemo(() => Array.from({ length: 4 }, (_, i) => {
    const d = new Date(ahora.getFullYear(), ahora.getMonth() - 1 + i, 1)
    return { anio: d.getFullYear(), mes: d.getMonth() + 1 }
  }), []) // eslint-disable-line react-hooks/exhaustive-deps
  const resumen = resumenMes(turnos ?? [], hoy)
  const proximos = (turnos ?? []).filter((t) => t.fecha >= hoy)
  const pasados = (turnos ?? []).filter((t) => t.fecha < hoy)

  return (
    <Box sx={{ maxWidth: 720 }}>
      <Encabezado titulo="Mis turnos" subtitulo="Turnos publicados por tu coordinador" />
      <TextField select fullWidth label="Mes" value={`${periodo.anio}-${periodo.mes}`} sx={{ maxWidth: { sm: 260 }, mb: 2 }}
        onChange={(e) => { const [a, m] = e.target.value.split('-').map(Number); setPeriodo({ anio: a, mes: m }) }}>
        {opciones.map((o) => <MenuItem key={`${o.anio}-${o.mes}`} value={`${o.anio}-${o.mes}`}>{meses[o.mes - 1]} {o.anio}</MenuItem>)}
      </TextField>

      {isLoading && <Stack spacing={1.5}><Skeleton variant="rounded" height={96} /><Skeleton variant="rounded" height={72} /></Stack>}
      {!isLoading && !turnos?.length && <Paper><Vacio texto="No tienes turnos publicados este mes." /></Paper>}

      {!!turnos?.length && (
        <Stack direction="row" useFlexGap flexWrap="wrap" spacing={1} sx={{ mb: 2 }} data-testid="resumen-mes">
          <Chip label={`${resumen.turnos} ${resumen.turnos === 1 ? 'turno' : 'turnos'}`} />
          <Chip icon={<AccessTimeIcon />} label={`${resumen.horas.toLocaleString('es-CL')} h`} />
          {resumen.pendientes > 0 && <Chip color="primary" variant="outlined" label={`${resumen.pendientes} por venir`} />}
        </Stack>
      )}

      {resumen.proximo && (
        <Paper data-testid="proximo-turno" sx={{ p: 2, mb: 2, bgcolor: 'primary.main', color: 'primary.contrastText' }}>
          <Typography variant="overline" sx={{ opacity: 0.85 }}>Tu próximo turno · {cuando(diasHasta(resumen.proximo.fecha, hoy))}</Typography>
          <Typography variant="h6" sx={{ fontWeight: 700, lineHeight: 1.2 }}>
            {DIAS[new Date(`${resumen.proximo.fecha}T12:00:00`).getDay()]} {fecha(resumen.proximo.fecha)}
          </Typography>
          <Typography>{resumen.proximo.turno} · {resumen.proximo.horaInicio}–{resumen.proximo.horaFin}</Typography>
        </Paper>
      )}

      <Stack spacing={1.25}>
        {proximos.map((t) => <TarjetaTurno key={t.asignacionId} t={t} hoy={hoy} destacado={t === resumen.proximo} />)}
      </Stack>
      {pasados.length > 0 && (
        <>
          <Typography variant="subtitle2" color="text.secondary" sx={{ mt: 3, mb: 1 }}>Turnos anteriores del mes</Typography>
          <Stack spacing={1}>
            {pasados.map((t) => <TarjetaTurno key={t.asignacionId} t={t} hoy={hoy} destacado={false} />)}
          </Stack>
        </>
      )}
      {!!turnos?.length && proximos.length === 0 && <Alert severity="info" sx={{ mt: 2 }}>No te quedan turnos por venir en este mes.</Alert>}
    </Box>
  )
}

function TarjetaTurno({ t, hoy, destacado }: { t: MiTurno; hoy: string; destacado: boolean }) {
  const pasado = t.fecha < hoy
  const dia = new Date(`${t.fecha}T12:00:00`)
  const puedePedir = t.estado === 'ASIGNADO' && !t.cubroUnReemplazo && !pasado
  return (
    <Paper data-testid="tarjeta-turno" variant="outlined"
      sx={{ p: 1.5, display: 'flex', gap: 1.5, alignItems: 'stretch', opacity: pasado ? 0.6 : 1,
        borderColor: destacado ? 'primary.main' : 'divider', borderWidth: destacado ? 2 : 1 }}>
      <Box sx={{ width: 56, flexShrink: 0, textAlign: 'center', borderRadius: 1.5, py: 0.75,
        bgcolor: destacado ? 'primary.main' : 'grey.100', color: destacado ? 'primary.contrastText' : 'text.primary' }}>
        <Typography variant="caption" sx={{ fontWeight: 700, display: 'block', lineHeight: 1.2 }}>{DIAS[dia.getDay()]}</Typography>
        <Typography sx={{ fontWeight: 800, fontSize: 22, lineHeight: 1.1 }}>{dia.getDate()}</Typography>
        <Typography variant="caption" sx={{ display: 'block', lineHeight: 1.2 }}>{meses[dia.getMonth()].slice(0, 3).toLowerCase()}</Typography>
      </Box>
      <Box sx={{ flex: 1, minWidth: 0 }}>
        <Typography sx={{ fontWeight: 700, overflowWrap: 'anywhere' }}>{t.turno}</Typography>
        <Typography variant="body2" color="text.secondary">{t.horaInicio}–{t.horaFin} · {horasTurno(t.horaInicio, t.horaFin).toLocaleString('es-CL')} h</Typography>
        <Stack direction="row" useFlexGap flexWrap="wrap" spacing={0.75} sx={{ mt: 0.75 }}>
          {destacado && <Chip size="small" color="primary" label="Próximo" />}
          {t.cubroUnReemplazo && <Chip size="small" color="secondary" icon={<SwapHorizIcon />} label="Cubro un reemplazo" />}
          {t.estado === 'REEMPLAZADO' && !t.cubroUnReemplazo && <Chip size="small" label="Lo cubre otra persona" />}
        </Stack>
        {puedePedir && (
          <Button size="small" variant="text" component={RouterLink} to={`/reemplazos?asignacion=${t.asignacionId}`}
            sx={{ mt: 0.5, ml: -1 }}>Pedir reemplazo</Button>
        )}
      </Box>
    </Paper>
  )
}
