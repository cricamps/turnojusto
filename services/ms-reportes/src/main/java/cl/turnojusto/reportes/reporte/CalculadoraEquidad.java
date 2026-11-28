package cl.turnojusto.reportes.reporte;

import cl.turnojusto.reportes.integracion.FuentesReportes.Cuota;
import cl.turnojusto.reportes.integracion.FuentesReportes.Equipo;
import cl.turnojusto.reportes.integracion.FuentesReportes.Persona;
import cl.turnojusto.reportes.integracion.FuentesReportes.ReemplazoAprobado;
import cl.turnojusto.reportes.integracion.FuentesReportes.Sucursal;
import cl.turnojusto.reportes.integracion.FuentesReportes.TurnoPublicado;
import cl.turnojusto.reportes.reporte.ReporteDtos.Consolidado;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaMes;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaPersona;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaSucursal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cálculo puro de los indicadores de equidad (sin Spring ni red, para probarlo aislado).
 *
 * <ul>
 *   <li>Turnos cubiertos: cada turno publicado suma a quien lo cubrió ({@code cubiertoPor}).</li>
 *   <li>Cuota esperada: la suma, mes a mes, de la cuota e = T × c / Σc con que se publicó cada
 *       calendario. Si un calendario no tiene propuesta (carga manual), T se reparte en partes
 *       iguales entre quienes aparecen en él, y se avisa.</li>
 *   <li>Desviación d = cubiertos − cuota esperada; el criterio se cumple con |d| ≤ 1 y
 *       excepciones ≤ 5 %.</li>
 * </ul>
 */
public final class CalculadoraEquidad {

    private CalculadoraEquidad() {
    }

    /** Datos de entrada ya leídos de los otros servicios. */
    public record Entrada(YearMonth desde, YearMonth hasta, List<TurnoPublicado> turnos,
                          List<ReemplazoAprobado> reemplazos, Map<Long, List<Cuota>> cuotasPorPropuesta,
                          List<Persona> directorio, List<Sucursal> sucursales, List<Equipo> equipos) {
    }

    /** Resultado del cálculo. */
    public record Resultado(Consolidado consolidado, List<FilaSucursal> sucursales, List<FilaPersona> personas,
                            List<FilaMes> porMes, List<String> avisos) {
    }

    public static Resultado calcular(Entrada e) {
        int meses = (int) (e.hasta().getYear() * 12L + e.hasta().getMonthValue()
                - e.desde().getYear() * 12L - e.desde().getMonthValue()) + 1;
        Map<Long, Persona> personas = e.directorio().stream()
                .collect(Collectors.toMap(Persona::id, Function.identity(), (a, b) -> a));
        Map<Long, String> nombresSucursal = e.sucursales().stream()
                .collect(Collectors.toMap(Sucursal::id, Sucursal::nombre, (a, b) -> a));
        Map<Long, Equipo> equipos = e.equipos().stream()
                .collect(Collectors.toMap(Equipo::id, Function.identity(), (a, b) -> a));
        Map<Long, ReemplazoAprobado> reemplazoDe = e.reemplazos().stream()
                .collect(Collectors.toMap(ReemplazoAprobado::asignacionId, Function.identity(), (a, b) -> a));
        List<String> avisos = new ArrayList<>();

        // Acumuladores por persona
        Map<Long, Acumulado> acc = new LinkedHashMap<>();
        Function<Long, Acumulado> de = id -> acc.computeIfAbsent(id, k -> new Acumulado());

        // Turnos por calendario para repartir la cuota
        Map<Long, List<TurnoPublicado>> porCalendario = e.turnos().stream()
                .collect(Collectors.groupingBy(TurnoPublicado::calendarioId, LinkedHashMap::new, Collectors.toList()));
        for (List<TurnoPublicado> turnosCal : porCalendario.values()) {
            TurnoPublicado primero = turnosCal.get(0);
            for (TurnoPublicado t : turnosCal) {
                de.apply(t.empleadoId()).asignados++;
                Acumulado quien = de.apply(t.cubiertoPor());
                quien.cubiertos++;
                quien.ultimaSucursal = t.sucursalId();
                quien.ultimoEquipo = t.equipoId();
                if (t.esExcepcion()) {
                    quien.excepciones++;
                }
                ReemplazoAprobado r = reemplazoDe.get(t.asignacionId());
                if (r != null) {
                    de.apply(r.solicitanteId()).dados++;
                    de.apply(r.reemplazanteId()).recibidos++;
                }
            }
            List<Cuota> cuotas = primero.propuestaId() == null ? null
                    : e.cuotasPorPropuesta().get(primero.propuestaId());
            if (cuotas != null && !cuotas.isEmpty()) {
                for (Cuota c : cuotas) {
                    Acumulado a = de.apply(c.empleadoId());
                    a.cuota += c.cuotaEsperada();
                    a.capacidad += c.capacidad();
                    a.ultimaSucursal = a.ultimaSucursal == null ? primero.sucursalId() : a.ultimaSucursal;
                    a.ultimoEquipo = a.ultimoEquipo == null ? primero.equipoId() : a.ultimoEquipo;
                }
            } else {
                Set<Long> titulares = turnosCal.stream().map(TurnoPublicado::empleadoId).collect(Collectors.toSet());
                double parte = (double) turnosCal.size() / titulares.size();
                titulares.forEach(id -> de.apply(id).cuota += parte);
                avisos.add("El calendario " + primero.calendarioId() + " (" + YearMonth.from(primero.fecha())
                        + ") no tiene propuesta asociada: su cuota se repartió en partes iguales.");
            }
        }

        // Filas por persona
        List<FilaPersona> filas = new ArrayList<>();
        acc.forEach((id, a) -> {
            Persona p = personas.get(id);
            Long sucursalId = p != null ? p.sucursalId() : a.ultimaSucursal;
            Long equipoId = p != null && p.equipoId() != null ? p.equipoId() : a.ultimoEquipo;
            Equipo eq = equipoId == null ? null : equipos.get(equipoId);
            filas.add(new FilaPersona(id, p != null ? p.nombre() : "Persona " + id + " (inactiva)", sucursalId,
                    nombresSucursal.getOrDefault(sucursalId, "Sucursal " + sucursalId), equipoId,
                    eq == null ? "—" : eq.nombre(), a.asignados, a.cubiertos, a.dados, a.recibidos, a.capacidad,
                    redondear(a.cuota), redondear(a.cubiertos - a.cuota), redondear((double) a.cubiertos / meses),
                    a.excepciones));
        });
        filas.sort(Comparator.comparing(FilaPersona::sucursal).thenComparing(FilaPersona::equipo)
                .thenComparing(FilaPersona::nombre));

        // Filas por sucursal (por la sucursal del calendario)
        Map<Long, List<TurnoPublicado>> porSucursal = e.turnos().stream()
                .collect(Collectors.groupingBy(TurnoPublicado::sucursalId, TreeMap::new, Collectors.toList()));
        List<FilaSucursal> sucursales = new ArrayList<>();
        porSucursal.forEach((sid, lista) -> {
            Set<Long> enSucursal = filas.stream().filter(f -> Objects.equals(f.sucursalId(), sid))
                    .map(FilaPersona::empleadoId).collect(Collectors.toSet());
            lista.forEach(t -> enSucursal.add(t.cubiertoPor()));
            double maxD = filas.stream().filter(f -> enSucursal.contains(f.empleadoId()))
                    .mapToDouble(f -> Math.abs(f.desviacion())).max().orElse(0);
            int exc = (int) lista.stream().filter(TurnoPublicado::esExcepcion).count();
            int reemplazos = (int) e.reemplazos().stream().filter(r -> Objects.equals(r.sucursalId(), sid)).count();
            int entre = (int) e.reemplazos().stream().filter(r -> "ENTRE_SUCURSALES".equals(r.tipo())
                    && (Objects.equals(r.sucursalId(), sid) || Objects.equals(r.sucursalReemplazanteId(), sid))).count();
            double pct = porcentaje(exc, lista.size());
            sucursales.add(new FilaSucursal(sid, nombresSucursal.getOrDefault(sid, "Sucursal " + sid), lista.size(),
                    enSucursal.size(), redondear(promedio(lista.size(), enSucursal.size())),
                    redondear(promedio(lista.size(), enSucursal.size()) / meses), redondear(maxD), exc, pct,
                    reemplazos, entre, cumple(maxD, pct)));
        });

        // Por mes
        Map<YearMonth, List<TurnoPublicado>> porMes = e.turnos().stream()
                .collect(Collectors.groupingBy(t -> YearMonth.from(t.fecha()), TreeMap::new, Collectors.toList()));
        List<FilaMes> mensual = new ArrayList<>();
        for (YearMonth m = e.desde(); !m.isAfter(e.hasta()); m = m.plusMonths(1)) {
            List<TurnoPublicado> lista = porMes.getOrDefault(m, List.of());
            Set<Long> quienes = lista.stream().map(TurnoPublicado::cubiertoPor).collect(Collectors.toSet());
            int reemp = (int) lista.stream().filter(t -> reemplazoDe.containsKey(t.asignacionId())).count();
            mensual.add(new FilaMes(m, lista.size(), quienes.size(), redondear(promedio(lista.size(), quienes.size())),
                    (int) lista.stream().filter(TurnoPublicado::esExcepcion).count(), reemp));
        }

        // Consolidado
        int total = e.turnos().size();
        int exc = (int) e.turnos().stream().filter(TurnoPublicado::esExcepcion).count();
        double maxD = filas.stream().mapToDouble(f -> Math.abs(f.desviacion())).max().orElse(0);
        int conTurnos = (int) filas.stream().filter(f -> f.cubiertos() > 0 || f.cuotaEsperada() > 0).count();
        int entre = (int) e.reemplazos().stream().filter(r -> "ENTRE_SUCURSALES".equals(r.tipo())).count();
        double pct = porcentaje(exc, total);
        Consolidado consolidado = new Consolidado(sucursales.size(), total, conTurnos,
                redondear(promedio(total, conTurnos)), redondear(promedio(total, conTurnos) / meses), redondear(maxD),
                exc, pct, e.reemplazos().size(), entre, total > 0 && cumple(maxD, pct));
        if (total == 0) {
            avisos.add("No hay calendarios publicados en el período elegido.");
        }
        return new Resultado(consolidado, sucursales, filas, mensual, avisos);
    }

    static boolean cumple(double desviacionMaxima, double pctExcepciones) {
        return desviacionMaxima <= ReporteDtos.DESVIACION_ACEPTADA + 1e-9
                && pctExcepciones <= ReporteDtos.PCT_EXCEPCIONES_ACEPTADO + 1e-9;
    }

    private static double promedio(int total, int personas) {
        return personas == 0 ? 0 : (double) total / personas;
    }

    private static double porcentaje(int parte, int total) {
        return total == 0 ? 0 : redondear(100.0 * parte / total);
    }

    static double redondear(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** Acumulador mutable por persona. */
    private static final class Acumulado {
        int asignados;
        int cubiertos;
        int dados;
        int recibidos;
        int capacidad;
        int excepciones;
        double cuota;
        Long ultimaSucursal;
        Long ultimoEquipo;
    }
}
