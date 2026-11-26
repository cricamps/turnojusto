import AddIcon from '@mui/icons-material/Add'
import DeleteIcon from '@mui/icons-material/DeleteOutline'
import {
  Alert, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, MenuItem, Paper, Skeleton, Stack,
  Table, TableBody, TableCell, TableHead, TableRow, TextField, Tooltip, Typography,
} from '@mui/material'
import { useEffect, useState } from 'react'
import { useCrearDiaEspecial, useEliminarDiaEspecial, useFeriados, useSucursales } from '../api/hooks'
import type { AlcanceFeriado, Perfil } from '../api/tipos'
import { Encabezado, Vacio } from '../componentes/Comunes'
import { useAvisar } from '../componentes/Notificador'
import { fecha, fechaCorta, hoyIso, meses } from '../util/formato'

const estiloAlcance: Record<AlcanceFeriado, { texto: string; bg: string; color: string }> = {
  NACIONAL: { texto: 'Nacional', bg: '#e0f2fe', color: '#075985' },
  REGIONAL: { texto: 'Regional', bg: '#ede9fe', color: '#5b21b6' },
  SUCURSAL: { texto: 'Día especial', bg: '#fef3c7', color: '#92400e' },
}

function DiaEspecialDialogo({ abierto, sucursalId, alCerrar, perfil }: { abierto: boolean; sucursalId: number | ''; alCerrar: () => void; perfil: Perfil }) {
  const { data: sucursales } = useSucursales()
  const crear = useCrearDiaEspecial()
  const avisar = useAvisar()
  const [f, setF] = useState({ sucursalId: 0, fecha: hoyIso(), nombre: '' })
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    if (abierto) { setF({ sucursalId: Number(sucursalId || perfil.sucursalId), fecha: hoyIso(), nombre: '' }); setError(null) }
  }, [abierto, sucursalId, perfil.sucursalId])
  const admin = perfil.rol === 'ADMINISTRADOR'
  return (
    <Dialog open={abierto} onClose={alCerrar} fullWidth maxWidth="xs">
      <DialogTitle>Nuevo día especial</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField select label="Sucursal" value={f.sucursalId || ''} disabled={!admin} onChange={(e) => setF({ ...f, sucursalId: Number(e.target.value) })}>
            {sucursales?.filter((s) => s.estado === 'ACTIVA').map((s) => <MenuItem key={s.id} value={s.id}>{s.nombre}</MenuItem>)}
          </TextField>
          <TextField label="Fecha" type="date" value={f.fecha} onChange={(e) => setF({ ...f, fecha: e.target.value })} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField label="Nombre" value={f.nombre} placeholder="Inventario anual" onChange={(e) => setF({ ...f, nombre: e.target.value })} />
          <Typography variant="caption" color="text.secondary">Ese día no se generan turnos solo en esta sucursal. Las demás sucursales no cambian.</Typography>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={alCerrar}>Cancelar</Button>
        <Button variant="contained" disabled={crear.isPending || !f.nombre.trim() || !f.sucursalId}
          onClick={() => crear.mutate({ ...f, nombre: f.nombre.trim() }, {
            onSuccess: () => { avisar('Día especial registrado'); alCerrar() }, onError: (e) => setError(e.message),
          })}>Guardar</Button>
      </DialogActions>
    </Dialog>
  )
}

/** F6 · Calendario de feriados: nacionales, regionales y días especiales de la sucursal. */
export function Feriados({ perfil }: { perfil: Perfil }) {
  const admin = perfil.rol === 'ADMINISTRADOR'
  const puedeEditar = perfil.rol !== 'EMPLEADO'
  const { data: sucursales } = useSucursales()
  const [anio, setAnio] = useState(new Date().getFullYear() + (new Date().getMonth() === 11 ? 1 : 0))
  const [sucursalId, setSucursalId] = useState<number | ''>(admin ? '' : perfil.sucursalId)
  const { data: feriados, isLoading } = useFeriados(anio, sucursalId)
  const eliminar = useEliminarDiaEspecial()
  const avisar = useAvisar()
  const [nuevo, setNuevo] = useState(false)
  const nombreSucursal = (id: number | null) => sucursales?.find((s) => s.id === id)?.nombre ?? ''
  const porMes = new Map<number, typeof feriados>()
  feriados?.forEach((f) => {
    const m = Number(f.fecha.slice(5, 7))
    porMes.set(m, [...(porMes.get(m) ?? []), f])
  })

  return (
    <>
      <Encabezado titulo="Feriados" subtitulo="Los días de esta lista no generan turnos en la sucursal"
        acciones={puedeEditar && <Button variant="contained" startIcon={<AddIcon />} onClick={() => setNuevo(true)}>Nuevo día especial</Button>} />
      <Paper sx={{ p: 2, mb: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField select label="Año" value={anio} onChange={(e) => setAnio(Number(e.target.value))} sx={{ maxWidth: 140 }}>
            {[2026, 2027].map((a) => <MenuItem key={a} value={a}>{a}</MenuItem>)}
          </TextField>
          {admin && (
            <TextField select label="Sucursal" value={sucursalId} onChange={(e) => setSucursalId(e.target.value === '' ? '' : Number(e.target.value))} sx={{ maxWidth: 320 }}>
              <MenuItem value="">Todas las sucursales</MenuItem>
              {sucursales?.map((s) => <MenuItem key={s.id} value={s.id}>{s.nombre}</MenuItem>)}
            </TextField>
          )}
        </Stack>
      </Paper>
      {isLoading && <Skeleton height={300} />}
      {!isLoading && !feriados?.length && <Paper><Vacio texto="No hay feriados cargados para este año." /></Paper>}
      {!!feriados?.length && (
        <Paper>
          <Table size="small">
            <TableHead><TableRow><TableCell>Fecha</TableCell><TableCell>Feriado</TableCell><TableCell>Alcance</TableCell><TableCell>Aplica a</TableCell><TableCell /></TableRow></TableHead>
            <TableBody>
              {[...porMes.entries()].map(([m, lista]) => [
                <TableRow key={`m${m}`}><TableCell colSpan={5} sx={{ bgcolor: '#f8fafc', fontWeight: 700 }}>{meses[m - 1]}</TableCell></TableRow>,
                ...(lista ?? []).map((f) => {
                  const e = estiloAlcance[f.alcance]
                  return (
                    <TableRow key={f.id} hover>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>{fechaCorta(f.fecha)}<Typography variant="caption" display="block" color="text.secondary">{fecha(f.fecha)}</Typography></TableCell>
                      <TableCell>{f.nombre}{f.irrenunciable && <Chip size="small" label="Irrenunciable" sx={{ ml: 1, height: 20, bgcolor: '#fee2e2', color: '#991b1b' }} />}</TableCell>
                      <TableCell><Chip size="small" label={e.texto} sx={{ bgcolor: e.bg, color: e.color, height: 22 }} /></TableCell>
                      <TableCell>{f.alcance === 'NACIONAL' ? 'Todo el país' : f.alcance === 'REGIONAL' ? `Región ${f.regionCodigo}` : nombreSucursal(f.sucursalId)}</TableCell>
                      <TableCell align="right">
                        {f.editable && (
                          <Tooltip title="Eliminar día especial">
                            <IconButton onClick={() => eliminar.mutate(f.id, { onSuccess: () => avisar('Día especial eliminado'), onError: (x) => avisar(x.message, 'error') })}>
                              <DeleteIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                      </TableCell>
                    </TableRow>
                  )
                }),
              ])}
            </TableBody>
          </Table>
        </Paper>
      )}
      <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 1 }}>
        Los feriados nacionales y regionales se cargan con el calendario oficial de Chile y son iguales para todas las empresas.
      </Typography>
      {puedeEditar && <DiaEspecialDialogo abierto={nuevo} sucursalId={sucursalId} perfil={perfil} alCerrar={() => setNuevo(false)} />}
    </>
  )
}
