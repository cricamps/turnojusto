import AddIcon from '@mui/icons-material/Add'
import DeleteIcon from '@mui/icons-material/DeleteOutline'
import {
  Alert, Box, Button, Chip, IconButton, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow,
  TextField, Tooltip, Typography,
} from '@mui/material'
import { useState } from 'react'
import { useDisponibilidad, useEliminarRestriccion, useRegistrarRestriccion } from '../api/hooks'
import type { Rol, TipoRestriccion } from '../api/tipos'
import { fecha, hoyIso, nombreRestriccion } from '../util/formato'
import { Vacio } from './Comunes'
import { useAvisar } from './Notificador'

const colores: Record<TipoRestriccion, string> = { NO_PUEDE: '#fef3c7', VACACIONES: '#dbeafe', LICENCIA: '#fce7f3', PERMISO: '#e0e7ff' }

/**
 * F7 · Fechas en que una persona no puede cubrir turnos. El Empleado registra sus "no puede" y
 * vacaciones; el Coordinador y el Administrador, además, licencias y permisos.
 */
export function Disponibilidad({ empleadoId, rol, titulo }: { empleadoId: number; rol: Rol; titulo?: string }) {
  const { data: lista } = useDisponibilidad(empleadoId)
  const registrar = useRegistrarRestriccion()
  const eliminar = useEliminarRestriccion()
  const avisar = useAvisar()
  const tipos: TipoRestriccion[] = rol === 'EMPLEADO' ? ['NO_PUEDE', 'VACACIONES'] : ['NO_PUEDE', 'VACACIONES', 'LICENCIA', 'PERMISO']
  const [f, setF] = useState({ fechaDesde: hoyIso(), fechaHasta: hoyIso(), tipo: 'NO_PUEDE' as TipoRestriccion, motivo: '' })
  const [error, setError] = useState<string | null>(null)
  const invalido = !f.fechaDesde || !f.fechaHasta || f.fechaHasta < f.fechaDesde

  return (
    <Paper sx={{ p: 2.5 }}>
      {titulo && <Typography variant="h6" sx={{ mb: 1 }}>{titulo}</Typography>}
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Al generar la propuesta del mes no se asignan turnos en estas fechas, y la cuota de la persona se ajusta en proporción.
      </Typography>
      <Box component="form" onSubmit={(e) => {
        e.preventDefault()
        setError(null)
        registrar.mutate({ empleadoId, datos: { ...f, motivo: f.motivo.trim() } }, {
          onSuccess: () => { avisar('Restricción registrada'); setF({ ...f, motivo: '' }) },
          onError: (x) => setError(x.message),
        })
      }}>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} alignItems={{ md: 'flex-start' }}>
          <TextField select label="Tipo" value={f.tipo} onChange={(e) => setF({ ...f, tipo: e.target.value as TipoRestriccion })} sx={{ minWidth: 150 }}>
            {tipos.map((t) => <MenuItem key={t} value={t}>{nombreRestriccion[t]}</MenuItem>)}
          </TextField>
          <TextField label="Desde" type="date" value={f.fechaDesde} slotProps={{ inputLabel: { shrink: true } }}
            onChange={(e) => setF({ ...f, fechaDesde: e.target.value, fechaHasta: f.fechaHasta < e.target.value ? e.target.value : f.fechaHasta })} />
          <TextField label="Hasta" type="date" value={f.fechaHasta} slotProps={{ inputLabel: { shrink: true } }}
            error={f.fechaHasta < f.fechaDesde} helperText={f.fechaHasta < f.fechaDesde ? 'Anterior al inicio' : undefined}
            onChange={(e) => setF({ ...f, fechaHasta: e.target.value })} />
          <TextField label="Motivo (opcional)" value={f.motivo} onChange={(e) => setF({ ...f, motivo: e.target.value })}
            helperText="Sin datos de salud" slotProps={{ htmlInput: { maxLength: 200 } }} />
          <Button type="submit" variant="contained" startIcon={<AddIcon />} disabled={invalido || registrar.isPending} sx={{ whiteSpace: 'nowrap', minWidth: 120 }}>
            Registrar
          </Button>
        </Stack>
      </Box>
      {!lista?.length ? <Vacio texto="No hay restricciones registradas." /> : (
        <Table size="small" sx={{ mt: 2 }}>
          <TableHead><TableRow><TableCell>Tipo</TableCell><TableCell>Desde</TableCell><TableCell>Hasta</TableCell><TableCell>Motivo</TableCell><TableCell /></TableRow></TableHead>
          <TableBody>
            {lista.map((r) => (
              <TableRow key={r.id}>
                <TableCell><Chip size="small" label={nombreRestriccion[r.tipo]} sx={{ bgcolor: colores[r.tipo], height: 22 }} /></TableCell>
                <TableCell>{fecha(r.fechaDesde)}</TableCell>
                <TableCell>{fecha(r.fechaHasta)}</TableCell>
                <TableCell>{r.motivo ?? '—'}</TableCell>
                <TableCell align="right">
                  {r.eliminable && (
                    <Tooltip title="Eliminar">
                      <IconButton onClick={() => eliminar.mutate({ empleadoId, id: r.id }, { onSuccess: () => avisar('Restricción eliminada'), onError: (x) => avisar(x.message, 'error') })}>
                        <DeleteIcon fontSize="small" />
                      </IconButton>
                    </Tooltip>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </Paper>
  )
}
