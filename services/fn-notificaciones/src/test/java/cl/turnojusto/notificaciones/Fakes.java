package cl.turnojusto.notificaciones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dobles de prueba en memoria para el registro y el envío. */
final class Fakes {

    private Fakes() {
    }

    static final class Registro implements RegistroProcesados {
        final Map<String, Integer> procesados = new HashMap<>();

        @Override
        public boolean yaProcesado(String eventoId) {
            return procesados.containsKey(eventoId);
        }

        @Override
        public void marcarProcesado(String eventoId, String tipoEvento, int correos) {
            procesados.merge(eventoId, 1, Integer::sum);
        }
    }

    static final class Buzon implements EnvioCorreo {
        final List<Correo> enviados = new ArrayList<>();
        int fallarLasPrimeras;

        @Override
        public void enviar(Correo correo) {
            if (fallarLasPrimeras > 0) {
                fallarLasPrimeras--;
                throw new IllegalStateException("Communication Services no responde");
            }
            enviados.add(correo);
        }
    }
}
