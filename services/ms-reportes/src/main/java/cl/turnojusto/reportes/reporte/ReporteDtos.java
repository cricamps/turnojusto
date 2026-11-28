package cl.turnojusto.reportes.reporte;

import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;

/** Estructura del reporte de equidad (F11). */
public final class ReporteDtos {

    /** Criterio de aceptación: nadie se desvía más de ±1 turno de su cuota esperada. */
    public static final double DESVIACION_ACEPTADA = 1.0;
    /** Las excepciones no superan el 5 % de los turnos del período. */
    public static final double PCT_EXCEPCIONES_ACEPTADO = 5.0;

    private ReporteDtos() {
    }

    /**
     * Acumulado de una persona en el período.
     *
     * @param asignados     turnos en que figuraba como titular
     * @param cubiertos     turnos que realmente cubrió (un reemplazo suma a quien cubrió)
     * @param cuotaEsperada suma de e = T × c / Σc de cada mes publicado
     * @param desviacion    d = cubiertos − cuota esperada
     */
    public record FilaPersona(Long empleadoId, String nombre, Long sucursalId, String sucursal, Long equipoId,
                              String equipo, int asignados, int cubiertos, int reemplazosDados,
                              int reemplazosRecibidos, int capacidad, double cuotaEsperada, double desviacion,
                              double promedioMensual, int excepciones) {
    }

    /** Indicadores de una sucursal en el período. */
    public record FilaSucursal(Long sucursalId, String nombre, int turnosPersona, int personas,
                               double promedioPorPersona, double promedioMensualPorPersona, double desviacionMaxima,
                               int excepciones, double pctExcepciones, int reemplazos, int reemplazosEntreSucursales,
                               boolean cumpleCriterio) {
    }

    /** Totales de un mes (base del promedio mensual). */
    public record FilaMes(YearMonth mes, int turnosPersona, int personas, double promedioPorPersona, int excepciones,
                          int reemplazos) {
    }

    /** Consolidado de la empresa (o de la sucursal visible para un Coordinador). */
    public record Consolidado(int sucursales, int turnosPersona, int personas, double promedioPorPersona,
                              double promedioMensualPorPersona, double desviacionMaxima, int excepciones,
                              double pctExcepciones, int reemplazos, int reemplazosEntreSucursales,
                              boolean cumpleCriterio) {
    }

    public record ReporteEquidad(YearMonth desde, YearMonth hasta, int meses, Long sucursalId,
                                 OffsetDateTime generadoEn, Consolidado consolidado, List<FilaSucursal> sucursales,
                                 List<FilaPersona> personas, List<FilaMes> porMes, List<String> avisos) {
    }
}
