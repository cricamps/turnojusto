import EventIcon from '@mui/icons-material/EventOutlined'
import { Alert, Box, Button, Chip, MenuItem, Paper, Skeleton, Stack, TextField, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { useMemo, useState } from 'react'
import { useMisTurnos } from '../api/hooks'
import { Encabezado, Vacio } from '../componentes/Comunes'
import { fecha, fechaCorta, hoyIso, meses } from '../util/formato'

/** F9 · Mis turnos: calendario publicado de la persona, legible en el celular. */
export function MisTurnos() {
  const hoy = new Date()
  const [periodo, setPeriodo] = useState({ anio: hoy.getFullYear(), mes: hoy.getMonth() + 1 })
  const { data: turnos, isLoading } = useMisTurnos(periodo.anio, periodo.mes)
  const opciones = useMemo(() => Array.from({ length: 4 }, (_, i) => {
    const d = new Date(hoy.getFullYear(), hoy.getMonth() - 1 + i, 1)
    return { anio: d.getFullYear(), mes: d.getMonth() + 1 }
  }), []) // eslint-disable-line react-hooks/exhaustive-deps
  const proximo = turnos?.find((t) => t.fecha >= hoyIso())

  return (
    <>
      <Encabezado titulo="Mis turnos" subtitulo="Turnos publicados por tu coordinador" />
      <TextField select label="Mes" value={`${periodo.anio}-${periodo.mes}`} sx={{ maxWidth: 240, mb: 2 }}
        onChange={(e) => { const [a, m] = e.target.value.split('-').map(Number); setPeriodo({ anio: a, mes: m }) }}>
        {opciones.map((o) => <MenuItem key={`${o.anio}-${o.mes}`} value={`${o.anio}-${o.mes}`}>{meses[o.mes - 1]} {o.anio}</MenuItem>)}
      </TextField>
      {isLoading && <Skeleton height={200} />}
      {!isLoading && !turnos?.length && <Paper><Vacio texto="No tienes turnos publicados este mes." /></Paper>}
      {proximo && <Alert severity="info" sx={{ mb: 2 }}>Tu próximo turno es el {fechaCorta(proximo.fecha)} ({fecha(proximo.fecha)}) de {proximo.horaInicio} a {proximo.horaFin}.</Alert>}
      <Stack spacing={1.5}>
        {turnos?.map((t) => {
          const esProximo = t === proximo
          return (
            <Paper key={t.asignacionId} sx={{ p: 2, borderLeft: `4px solid ${esProximo ? '#0f766e' : '#e2e8f0'}`, opacity: t.fecha < hoyIso() ? 0.6 : 1 }}>
              <Stack direction="row" spacing={2} alignItems="center">
                <EventIcon color={esProximo ? 'primary' : 'disabled'} />
                <Box sx={{ flex: 1, minWidth: 0 }}>
                  <Typography sx={{ fontWeight: 700 }}>{fechaCorta(t.fecha)}</Typography>
                  <Typography variant="body2" color="text.secondary">{t.turno} · {t.horaInicio}–{t.horaFin}</Typography>
                </Box>
                {esProximo && <Chip size="small" color="primary" label="Próximo" />}
                {t.cubroUnReemplazo && <Chip size="small" label="Cubro un reemplazo" />}
                {t.estado === 'REEMPLAZADO' && !t.cubroUnReemplazo && <Chip size="small" label="Lo cubre otra persona" />}
                {t.estado === 'ASIGNADO' && !t.cubroUnReemplazo && t.fecha >= hoyIso() && (
                  <Button size="small" component={RouterLink} to={`/reemplazos?asignacion=${t.asignacionId}`}>Pedir reemplazo</Button>
                )}
              </Stack>
            </Paper>
          )
        })}
      </Stack>
    </>
  )
}
