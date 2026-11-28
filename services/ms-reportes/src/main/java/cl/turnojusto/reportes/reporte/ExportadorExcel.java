package cl.turnojusto.reportes.reporte;

import cl.turnojusto.reportes.reporte.ReporteDtos.Consolidado;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaMes;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaPersona;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaSucursal;
import cl.turnojusto.reportes.reporte.ReporteDtos.ReporteEquidad;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Exporta el reporte de equidad a Excel (.xlsx) con Apache POI: hojas Resumen, Personas,
 * Sucursales y Por mes. Las columnas tienen ancho fijo (no se usa autoSizeColumn porque requiere
 * fuentes del sistema que la imagen liviana del contenedor no trae) y la desviación fuera de ±1
 * queda resaltada.
 */
@Component
public class ExportadorExcel {

    private static final Locale ES = Locale.forLanguageTag("es-CL");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    public byte[] exportar(ReporteEquidad r) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Estilos e = new Estilos(libro);
            resumen(libro.createSheet("Resumen"), r, e);
            personas(libro.createSheet("Personas"), r.personas(), e);
            sucursales(libro.createSheet("Sucursales"), r.sucursales(), e);
            porMes(libro.createSheet("Por mes"), r.porMes(), e);
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo generar el Excel", ex);
        }
    }

    private static void resumen(Sheet h, ReporteEquidad r, Estilos e) {
        h.setColumnWidth(0, 38 * 256);
        h.setColumnWidth(1, 22 * 256);
        Row t = h.createRow(0);
        celda(t, 0, "TurnoJusto · Reporte de equidad", e.titulo);
        h.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));
        Consolidado c = r.consolidado();
        Object[][] filas = {
            {"Período", periodo(r)},
            {"Meses", r.meses()},
            {"Alcance", r.sucursalId() == null ? "Toda la empresa" : "Sucursal " + nombreSucursal(r)},
            {"Generado", r.generadoEn().format(FECHA_HORA)},
            {null, null},
            {"Turnos-persona publicados", c.turnosPersona()},
            {"Personas con turnos o cuota", c.personas()},
            {"Promedio de turnos por persona", c.promedioPorPersona()},
            {"Promedio mensual por persona", c.promedioMensualPorPersona()},
            {"Desviación máxima |d| (turnos)", c.desviacionMaxima()},
            {"Excepciones", c.excepciones()},
            {"% de excepciones", c.pctExcepciones()},
            {"Reemplazos aprobados", c.reemplazos()},
            {"Reemplazos entre sucursales", c.reemplazosEntreSucursales()},
            {"Cumple el criterio (|d| ≤ 1 y excepciones ≤ 5 %)", c.cumpleCriterio() ? "Sí" : "No"},
        };
        int i = 2;
        for (Object[] f : filas) {
            Row row = h.createRow(i++);
            if (f[0] == null) {
                continue;
            }
            celda(row, 0, (String) f[0], e.etiqueta);
            valor(row, 1, f[1], e);
        }
        i++;
        celda(h.createRow(i++), 0, "Cómo leerlo", e.etiqueta);
        for (String texto : List.of(
                "Cuota esperada e = T × c / Σc: proporcional a la disponibilidad de cada persona en cada mes publicado.",
                "Desviación d = turnos cubiertos − cuota esperada. Un reemplazo suma a quien cubrió el turno.",
                "Las celdas de desviación en rojo superan ±1 turno.")) {
            celda(h.createRow(i++), 0, texto, e.texto);
        }
        for (String aviso : r.avisos()) {
            celda(h.createRow(i++), 0, "Aviso: " + aviso, e.texto);
        }
    }

    private static void personas(Sheet h, List<FilaPersona> filas, Estilos e) {
        String[] titulos = {"Persona", "Sucursal", "Equipo", "Asignados", "Cubiertos", "Reemplazos dados",
            "Reemplazos recibidos", "Capacidad c", "Cuota esperada e", "Desviación d", "Promedio mensual",
            "Excepciones"};
        int[] anchos = {28, 26, 18, 11, 11, 12, 12, 12, 14, 13, 13, 12};
        encabezado(h, titulos, anchos, e);
        int i = 1;
        for (FilaPersona f : filas) {
            Row row = h.createRow(i++);
            celda(row, 0, f.nombre(), e.texto);
            celda(row, 1, f.sucursal(), e.texto);
            celda(row, 2, f.equipo(), e.texto);
            numero(row, 3, f.asignados(), e.entero);
            numero(row, 4, f.cubiertos(), e.entero);
            numero(row, 5, f.reemplazosDados(), e.entero);
            numero(row, 6, f.reemplazosRecibidos(), e.entero);
            numero(row, 7, f.capacidad(), e.entero);
            numero(row, 8, f.cuotaEsperada(), e.decimal);
            numero(row, 9, f.desviacion(), Math.abs(f.desviacion()) > ReporteDtos.DESVIACION_ACEPTADA ? e.alerta : e.decimal);
            numero(row, 10, f.promedioMensual(), e.decimal);
            numero(row, 11, f.excepciones(), e.entero);
        }
        h.createFreezePane(1, 1);
        if (!filas.isEmpty()) {
            h.setAutoFilter(new CellRangeAddress(0, filas.size(), 0, titulos.length - 1));
        }
    }

    private static void sucursales(Sheet h, List<FilaSucursal> filas, Estilos e) {
        String[] titulos = {"Sucursal", "Turnos-persona", "Personas", "Promedio por persona",
            "Promedio mensual por persona", "Desviación máxima", "Excepciones", "% excepciones", "Reemplazos",
            "Entre sucursales", "Cumple criterio"};
        int[] anchos = {28, 14, 11, 14, 16, 14, 12, 13, 12, 13, 13};
        encabezado(h, titulos, anchos, e);
        int i = 1;
        for (FilaSucursal f : filas) {
            Row row = h.createRow(i++);
            celda(row, 0, f.nombre(), e.texto);
            numero(row, 1, f.turnosPersona(), e.entero);
            numero(row, 2, f.personas(), e.entero);
            numero(row, 3, f.promedioPorPersona(), e.decimal);
            numero(row, 4, f.promedioMensualPorPersona(), e.decimal);
            numero(row, 5, f.desviacionMaxima(), f.desviacionMaxima() > ReporteDtos.DESVIACION_ACEPTADA ? e.alerta : e.decimal);
            numero(row, 6, f.excepciones(), e.entero);
            numero(row, 7, f.pctExcepciones(), e.decimal);
            numero(row, 8, f.reemplazos(), e.entero);
            numero(row, 9, f.reemplazosEntreSucursales(), e.entero);
            celda(row, 10, f.cumpleCriterio() ? "Sí" : "No", e.texto);
        }
        h.createFreezePane(1, 1);
    }

    private static void porMes(Sheet h, List<FilaMes> filas, Estilos e) {
        String[] titulos = {"Mes", "Turnos-persona", "Personas", "Promedio por persona", "Excepciones", "Reemplazos"};
        int[] anchos = {18, 14, 11, 14, 12, 12};
        encabezado(h, titulos, anchos, e);
        int i = 1;
        for (FilaMes f : filas) {
            Row row = h.createRow(i++);
            String mes = f.mes().getMonth().getDisplayName(TextStyle.FULL, ES);
            celda(row, 0, Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + " " + f.mes().getYear(), e.texto);
            numero(row, 1, f.turnosPersona(), e.entero);
            numero(row, 2, f.personas(), e.entero);
            numero(row, 3, f.promedioPorPersona(), e.decimal);
            numero(row, 4, f.excepciones(), e.entero);
            numero(row, 5, f.reemplazos(), e.entero);
        }
        h.createFreezePane(0, 1);
    }

    // ------------------------------------------------------------------ apoyo

    private static String periodo(ReporteEquidad r) {
        return r.desde().equals(r.hasta()) ? r.desde().toString() : r.desde() + " a " + r.hasta();
    }

    private static String nombreSucursal(ReporteEquidad r) {
        return r.sucursales().stream().filter(s -> s.sucursalId().equals(r.sucursalId())).map(FilaSucursal::nombre)
                .findFirst().orElse(String.valueOf(r.sucursalId()));
    }

    private static void encabezado(Sheet h, String[] titulos, int[] anchos, Estilos e) {
        Row row = h.createRow(0);
        row.setHeightInPoints(30);
        for (int i = 0; i < titulos.length; i++) {
            celda(row, i, titulos[i], e.encabezado);
            h.setColumnWidth(i, anchos[i] * 256);
        }
    }

    private static void celda(Row row, int col, String texto, CellStyle estilo) {
        Cell c = row.createCell(col);
        c.setCellValue(texto);
        c.setCellStyle(estilo);
    }

    private static void numero(Row row, int col, double v, CellStyle estilo) {
        Cell c = row.createCell(col);
        c.setCellValue(v);
        c.setCellStyle(estilo);
    }

    private static void valor(Row row, int col, Object v, Estilos e) {
        if (v instanceof Integer n) {
            numero(row, col, n, e.entero);
        } else if (v instanceof Double d) {
            numero(row, col, d, e.decimal);
        } else {
            celda(row, col, String.valueOf(v), e.texto);
        }
    }

    /** Estilos del libro (se crean una vez: Excel limita la cantidad de estilos). */
    private static final class Estilos {
        final CellStyle titulo;
        final CellStyle encabezado;
        final CellStyle etiqueta;
        final CellStyle texto;
        final CellStyle entero;
        final CellStyle decimal;
        final CellStyle alerta;

        Estilos(XSSFWorkbook libro) {
            Font negrita = libro.createFont();
            negrita.setBold(true);
            Font grande = libro.createFont();
            grande.setBold(true);
            grande.setFontHeightInPoints((short) 14);
            Font blanca = libro.createFont();
            blanca.setBold(true);
            blanca.setColor(IndexedColors.WHITE.getIndex());
            Font roja = libro.createFont();
            roja.setBold(true);
            roja.setColor(IndexedColors.DARK_RED.getIndex());
            short dosDecimales = libro.createDataFormat().getFormat("0.00");
            short sinDecimales = libro.createDataFormat().getFormat("0");

            titulo = libro.createCellStyle();
            titulo.setFont(grande);
            encabezado = libro.createCellStyle();
            encabezado.setFont(blanca);
            encabezado.setFillForegroundColor(IndexedColors.SEA_GREEN.getIndex());
            encabezado.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            encabezado.setWrapText(true);
            bordes(encabezado);
            etiqueta = libro.createCellStyle();
            etiqueta.setFont(negrita);
            texto = libro.createCellStyle();
            bordes(texto);
            entero = libro.createCellStyle();
            entero.setDataFormat(sinDecimales);
            bordes(entero);
            decimal = libro.createCellStyle();
            decimal.setDataFormat(dosDecimales);
            bordes(decimal);
            alerta = libro.createCellStyle();
            alerta.setDataFormat(dosDecimales);
            alerta.setFont(roja);
            alerta.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            alerta.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            bordes(alerta);
        }

        private static void bordes(CellStyle s) {
            s.setBorderBottom(BorderStyle.THIN);
            s.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        }
    }
}
