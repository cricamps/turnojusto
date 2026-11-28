import DownloadIcon from '@mui/icons-material/FileDownloadOutlined'
import FunctionsIcon from '@mui/icons-material/Functions'
import PercentIcon from '@mui/icons-material/Percent'
import StraightenIcon from '@mui/icons-material/Straighten'
import SwapIcon from '@mui/icons-material/SwapHoriz'
import {
  Alert, Box, Button, Chip, LinearProgress, MenuItem, Paper, Skeleton, Stack, Table, TableBody, TableCell,
  TableContainer, TableHead, TableRow, TextField, Typography,
} from '@mui/material'
import { useMemo, useState } from 'react'
import { descargar } from '../api/cliente'
import { rutaReporte, useReporteEquidad, useSucursales } from '../api/hooks'
import type { FilaPersonaReporte, Perfil } from '../api/tipos'
import { Encabezado, Kpi, Vacio } from '../componentes/Comunes'
import { useAvisar } from '../componentes/Notificador'
import { decimal, fechaHora, meses } from '../util/formato'
import { rangoMeses, tonoDesviacion } from '../util/reemplazos'

const etiquetaMes = (am: string) => {
  const [a, m] = am.split('-').map(Number)
  return `${meses[m - 1]} ${a}`
}

/**
 * F11 · Reportes de equidad: acumulado y promedio mensual por persona, por sucursal y
 * consolidado, con la desviación respecto de la cuota esperada, y exportación a Excel.
 */
export function Reportes({ perfil }: { perfil: Perfil }) {
  const avisar = useAvisar()
  const hoy = new Date()
  const opciones = useMemo(() => Array.from({ length: 14 }, (_, i) => {
    const d = new Date(hoy.getFullYear(), hoy.getMonth() - 11 + i, 1)
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
  }), []) // eslint-disable-line react-hooks/exhaustive-deps
  const actual = opciones[11]
  const [desde, setDesde] = useState(opciones[10])
  const [hasta, setHasta] = useState(opciones[12])
  const [sucursalId, setSucursalId] = useState<number | ''>('')
  const [descargando, setDescargando] = useState(false)
  const esAdmin = perfil.rol === 'ADMINISTRADOR'
  const { data: sucursales = [] } = useSucursales()
  const rangoValido = desde <= hasta
  const { data: r, isLoading, error } = useReporteEquidad(desde, rangoValido ? hasta : desde, esAdmin ? sucursalId : '')

  const exportar = async () => {
    setDescargando(true)
    try {
      await descargar(`/api/v1/reportes/equidad/excel?${rutaReporte(desde, hasta, esAdmin ? sucursalId : '')}`,
        `TurnoJusto_equidad_${desde}_${hasta}.xlsx`)
    } catch (e) {
      avisar((e as Error).message, 'error')
    } finally {
      setDescargando(false)
    }
  }

  const c = r?.consolidado
  const maxMes = Math.max(1, ...(r?.porMes.map((m) => m.turnosPersona) ?? [1]))
  return (
    <>
      <Encabezado titulo="Reportes"
        subtitulo={esAdmin ? 'Equidad de turnos por persona, sucursal y empresa' : 'Equidad de turnos de tu sucursal'}
        acciones={<Button variant="contained" startIcon={<DownloadIcon />} onClick={exportar}
          disabled={descargando || !rangoValido || !r}>{descargando ? 'Generando…' : 'Exportar a Excel'}</Button>} />

      <Paper sx={{ p: 2, mb: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField select label="Desde" value={desde} onChange={(e) => setDesde(e.target.value)} sx={{ minWidth: 180 }}>
            {opciones.map((o) => <MenuItem key={o} value={o}>{etiquetaMes(o)}{o === actual ? ' (actual)' : ''}</MenuItem>)}
          </TextField>
          <TextField select label="Hasta" value={hasta} onChange={(e) => setHasta(e.target.value)} sx={{ minWidth: 180 }}
            error={!rangoValido} helperText={rangoValido ? `${rangoMeses(desde, hasta).length} meses` : 'Debe ser igual o posterior a «Desde»'}>
            {opciones.map((o) => <MenuItem key={o} value={o}>{etiquetaMes(o)}{o === actual ? ' (actual)' : ''}</MenuItem>)}
          </TextField>
          {esAdmin && (
            <TextField select label="Sucursal" value={sucursalId} sx={{ minWidth: 220 }}
              InputLabelProps={{ shrink: true }} SelectProps={{ displayEmpty: true }}
              onChange={(e) => setSucursalId(e.target.value === '' ? '' : Number(e.target.value))}>
              <MenuItem value="">Toda la empresa</MenuItem>
              {sucursales.map((s) => <MenuItem key={s.id} value={s.id}>{s.nombre}</MenuItem>)}
            </TextField>
          )}
        </Stack>
      </Paper>

      {isLoading && <Skeleton height={260} />}
      {error && <Alert severity="error">{(error as Error).message}</Alert>}
      {r && c && (
        <>
          <Stack direction="row" spacing={2} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 2 }}>
            <Kpi icono={<FunctionsIcon fontSize="small" />} titulo="Turnos-persona publicados" valor={c.turnosPersona}
              detalle={`${c.personas} personas · ${decimal(c.promedioMensualPorPersona)} por persona al mes`} />
            <Kpi icono={<StraightenIcon fontSize="small" />} titulo="Desviación máxima |d|" valor={decimal(c.desviacionMaxima)}
              detalle="Meta: 1 turno o menos" />
            <Kpi icono={<PercentIcon fontSize="small" />} titulo="Excepciones" valor={`${decimal(c.pctExcepciones, 1)} %`}
              detalle={`${c.excepciones} turnos · meta: 5 % o menos`} />
            <Kpi icono={<SwapIcon fontSize="small" />} titulo="Reemplazos aprobados" valor={c.reemplazos}
              detalle={`${c.reemplazosEntreSucursales} entre sucursales`} />
          </Stack>

          {c.turnosPersona > 0 && (
            <Alert severity={c.cumpleCriterio ? 'success' : 'warning'} sx={{ mb: 2 }}>
              {c.cumpleCriterio
                ? 'Se cumple el criterio de equidad: nadie se desvía más de 1 turno de su cuota y las excepciones no superan el 5 %.'
                : 'No se cumple el criterio de equidad en el período: revisa las personas marcadas en rojo.'}
            </Alert>
          )}
          {r.avisos.map((a) => <Alert key={a} severity="info" sx={{ mb: 1 }}>{a}</Alert>)}

          {c.turnosPersona === 0 ? (
            <Paper><Vacio texto="No hay calendarios publicados en el período elegido." /></Paper>
          ) : (
            <>
              <Typography variant="h6" sx={{ mt: 3, mb: 1 }}>Por sucursal</Typography>
              <TableContainer component={Paper}>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Sucursal</TableCell>
                      <TableCell align="right">Turnos-persona</TableCell>
                      <TableCell align="right">Personas</TableCell>
                      <TableCell align="right">Promedio mensual</TableCell>
                      <TableCell align="right">Desviación máx.</TableCell>
                      <TableCell align="right">Excepciones</TableCell>
                      <TableCell align="right">Reemplazos</TableCell>
                      <TableCell>Criterio</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {r.sucursales.map((s) => (
                      <TableRow key={s.sucursalId}>
                        <TableCell sx={{ fontWeight: 600 }}>{s.nombre}</TableCell>
                        <TableCell align="right">{s.turnosPersona}</TableCell>
                        <TableCell align="right">{s.personas}</TableCell>
                        <TableCell align="right">{decimal(s.promedioMensualPorPersona)}</TableCell>
                        <TableCell align="right">{decimal(s.desviacionMaxima)}</TableCell>
                        <TableCell align="right">{s.excepciones} ({decimal(s.pctExcepciones, 1)} %)</TableCell>
                        <TableCell align="right">{s.reemplazos}{s.reemplazosEntreSucursales ? ` (${s.reemplazosEntreSucursales} entre suc.)` : ''}</TableCell>
                        <TableCell><Chip size="small" label={s.cumpleCriterio ? 'Cumple' : 'No cumple'}
                          sx={{ bgcolor: s.cumpleCriterio ? '#dcfce7' : '#fee2e2', color: s.cumpleCriterio ? '#15803d' : '#b91c1c' }} /></TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>

              <Typography variant="h6" sx={{ mt: 3, mb: 1 }}>Por persona</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                Cuota esperada e = T × c / Σc de cada mes publicado; desviación d = turnos cubiertos − e. Un reemplazo suma a quien cubrió el turno.
              </Typography>
              <TablaPersonas filas={r.personas} />

              <Typography variant="h6" sx={{ mt: 3, mb: 1 }}>Por mes</Typography>
              <Paper sx={{ p: 2 }}>
                <Stack spacing={1.5}>
                  {r.porMes.map((m) => (
                    <Stack key={m.mes} direction="row" spacing={2} alignItems="center">
                      <Typography variant="body2" sx={{ width: 140 }}>{etiquetaMes(m.mes)}</Typography>
                      <Box sx={{ flex: 1 }}>
                        <LinearProgress variant="determinate" value={(100 * m.turnosPersona) / maxMes}
                          sx={{ height: 10, borderRadius: 5 }} aria-label={`${m.turnosPersona} turnos-persona`} />
                      </Box>
                      <Typography variant="body2" sx={{ width: 260, textAlign: 'right' }} color="text.secondary">
                        {m.turnosPersona} turnos · {decimal(m.promedioPorPersona)} por persona · {m.reemplazos} reempl.
                      </Typography>
                    </Stack>
                  ))}
                </Stack>
              </Paper>
              <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 2 }}>
                Generado el {fechaHora(r.generadoEn)} con los calendarios publicados.
              </Typography>
            </>
          )}
        </>
      )}
    </>
  )
}

function TablaPersonas({ filas }: { filas: FilaPersonaReporte[] }) {
  return (
    <TableContainer component={Paper}>
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Persona</TableCell>
            <TableCell>Sucursal · equipo</TableCell>
            <TableCell align="right">Asignados</TableCell>
            <TableCell align="right">Cubiertos</TableCell>
            <TableCell align="right">Reempl. dados / recibidos</TableCell>
            <TableCell align="right">Cuota e</TableCell>
            <TableCell align="right">Desviación d</TableCell>
            <TableCell align="right">Prom. mensual</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {filas.map((f) => {
            const alerta = tonoDesviacion(f.desviacion) === 'alerta'
            return (
              <TableRow key={f.empleadoId}>
                <TableCell sx={{ fontWeight: 600 }}>{f.nombre}</TableCell>
                <TableCell>{f.sucursal} · {f.equipo}</TableCell>
                <TableCell align="right">{f.asignados}</TableCell>
                <TableCell align="right">{f.cubiertos}</TableCell>
                <TableCell align="right">{f.reemplazosDados} / {f.reemplazosRecibidos}</TableCell>
                <TableCell align="right">{decimal(f.cuotaEsperada)}</TableCell>
                <TableCell align="right">
                  <Chip size="small" label={`${f.desviacion > 0 ? '+' : ''}${decimal(f.desviacion)}`}
                    sx={{ bgcolor: alerta ? '#fee2e2' : '#dcfce7', color: alerta ? '#b91c1c' : '#15803d', fontWeight: 600 }} />
                </TableCell>
                <TableCell align="right">{decimal(f.promedioMensual)}</TableCell>
              </TableRow>
            )
          })}
        </TableBody>
      </Table>
    </TableContainer>
  )
}
