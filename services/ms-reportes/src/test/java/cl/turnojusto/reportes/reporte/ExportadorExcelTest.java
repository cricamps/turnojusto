package cl.turnojusto.reportes.reporte;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.reportes.reporte.ReporteDtos.Consolidado;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaMes;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaPersona;
import cl.turnojusto.reportes.reporte.ReporteDtos.FilaSucursal;
import cl.turnojusto.reportes.reporte.ReporteDtos.ReporteEquidad;
import java.io.ByteArrayInputStream;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExportadorExcelTest {

    @Test
    @DisplayName("F11: el Excel trae las hojas Resumen, Personas, Sucursales y Por mes con sus datos")
    void exporta() throws Exception {
        YearMonth dic = YearMonth.of(2026, 12);
        ReporteEquidad r = new ReporteEquidad(dic, dic, 1, null, OffsetDateTime.parse("2026-12-01T10:00:00-03:00"),
                new Consolidado(1, 12, 5, 2.4, 2.4, 1.5, 0, 0, 1, 0, false),
                List.of(new FilaSucursal(1001L, "Casa Matriz", 12, 5, 2.4, 2.4, 1.5, 0, 0, 1, 0, false)),
                List.of(new FilaPersona(1L, "Carlos Soto", 1001L, "Casa Matriz", 2001L, "Cajas", 3, 3, 0, 0, 6, 2.67,
                        0.33, 3, 0), new FilaPersona(2L, "Benjamín Martínez", 1001L, "Casa Matriz", 2001L, "Cajas", 2,
                        1, 1, 0, 8, 2.67, -1.67, 1, 0)),
                List.of(new FilaMes(dic, 12, 5, 2.4, 0, 1)), List.of("Aviso de prueba"));
        byte[] bytes = new ExportadorExcel().exportar(r);
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(libro.getNumberOfSheets()).isEqualTo(4);
            assertThat(libro.getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).contains("Reporte de equidad");
            var personas = libro.getSheet("Personas");
            assertThat(personas.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Carlos Soto");
            assertThat(personas.getRow(2).getCell(9).getNumericCellValue()).isEqualTo(-1.67);
            assertThat(personas.getRow(2).getCell(9).getCellStyle().getFillForegroundColor())
                    .isNotEqualTo(personas.getRow(1).getCell(9).getCellStyle().getFillForegroundColor());
            assertThat(libro.getSheet("Sucursales").getRow(1).getCell(10).getStringCellValue()).isEqualTo("No");
            assertThat(libro.getSheet("Por mes").getRow(1).getCell(0).getStringCellValue()).isEqualTo("Diciembre 2026");
        }
    }
}
