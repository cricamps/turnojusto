package cl.turnojusto.turnos.notificacion;

import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados.Contacto;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Arma la lista de destinatarios que viaja en cada evento para que fn-notificaciones envíe los
 * correos sin consultar otros servicios (event-carried state transfer).
 *
 * <p>Si ms-empleados no responde o no hay un usuario en la petición (por ejemplo, el proceso que
 * vence solicitudes), el evento se guarda igual con la lista vacía: un aviso nunca bloquea una
 * operación de negocio.</p>
 */
public class Destinatarios {

    private static final Logger LOG = LoggerFactory.getLogger(Destinatarios.class);

    private final ConsultaEmpleados empleados;

    public Destinatarios(ConsultaEmpleados empleados) {
        this.empleados = empleados;
    }

    /** Pedido de destinatarios: personas con su motivo y sucursales cuyos coordinadores se avisan. */
    public static Pedido pedido() {
        return new Pedido();
    }

    public List<Map<String, Object>> resolver(Pedido pedido) {
        if (pedido.personas.isEmpty() && pedido.sucursales.isEmpty()) {
            return List.of();
        }
        List<Contacto> contactos;
        try {
            contactos = empleados.contactos(pedido.personas.keySet(), pedido.sucursales.keySet());
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron obtener los destinatarios del aviso: {}", e.getMessage());
            return List.of();
        }
        Map<Long, Map<String, Object>> resultado = new LinkedHashMap<>();
        // Primero las personas involucradas, en el orden pedido; después los coordinadores.
        for (Map.Entry<Long, String> p : pedido.personas.entrySet()) {
            contactos.stream().filter(c -> c.id().equals(p.getKey())).findFirst()
                    .ifPresent(c -> resultado.putIfAbsent(c.id(), fila(c, p.getValue())));
        }
        for (Contacto c : contactos) {
            String motivo = pedido.sucursales.get(c.sucursalId());
            if (motivo != null && "COORDINADOR".equals(c.rol())) {
                resultado.putIfAbsent(c.id(), fila(c, motivo));
            }
        }
        return new ArrayList<>(resultado.values());
    }

    private static Map<String, Object> fila(Contacto c, String motivo) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("empleadoId", c.id());
        d.put("nombre", c.nombre());
        d.put("correo", c.correo());
        d.put("motivo", motivo);
        return d;
    }

    /** Personas (id → motivo) y sucursales (id → motivo de sus coordinadores). */
    public static final class Pedido {

        private final Map<Long, String> personas = new LinkedHashMap<>();
        private final Map<Long, String> sucursales = new LinkedHashMap<>();

        public Pedido persona(Long id, String motivo) {
            if (id != null) {
                personas.putIfAbsent(id, motivo);
            }
            return this;
        }

        public Pedido coordinadoresDe(Long sucursalId, String motivo) {
            if (sucursalId != null) {
                sucursales.putIfAbsent(sucursalId, motivo);
            }
            return this;
        }
    }
}
