package cl.turnojusto.notificaciones;

import com.azure.data.tables.TableClient;
import com.azure.data.tables.TableClientBuilder;
import com.azure.data.tables.models.TableEntity;
import com.azure.data.tables.models.TableServiceException;
import java.time.OffsetDateTime;

/**
 * Registro de eventos procesados en Azure Table Storage (la cuenta de almacenamiento de la propia
 * Function App). Clave de partición: el tipo de evento; clave de fila: el identificador del evento.
 */
public class TablaProcesados implements RegistroProcesados {

    static final String TABLA = "NotificacionesProcesadas";
    private static final String PARTICION = "evento";

    private final TableClient tabla;

    public TablaProcesados(String conexion) {
        this.tabla = new TableClientBuilder().connectionString(conexion).tableName(TABLA).buildClient();
        try {
            tabla.createTable();
        } catch (TableServiceException e) {
            if (e.getResponse().getStatusCode() != 409) {
                throw e;
            }
        }
    }

    @Override
    public boolean yaProcesado(String eventoId) {
        try {
            tabla.getEntity(PARTICION, eventoId);
            return true;
        } catch (TableServiceException e) {
            if (e.getResponse().getStatusCode() == 404) {
                return false;
            }
            throw e;
        }
    }

    @Override
    public void marcarProcesado(String eventoId, String tipoEvento, int correos) {
        TableEntity fila = new TableEntity(PARTICION, eventoId)
                .addProperty("TipoEvento", tipoEvento)
                .addProperty("Correos", correos)
                .addProperty("ProcesadoEn", OffsetDateTime.now().toString());
        try {
            tabla.createEntity(fila);
        } catch (TableServiceException e) {
            if (e.getResponse().getStatusCode() != 409) {
                throw e;
            }
        }
    }
}
