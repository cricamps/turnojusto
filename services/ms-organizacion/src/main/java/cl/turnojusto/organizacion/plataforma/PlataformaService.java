package cl.turnojusto.organizacion.plataforma;

import cl.turnojusto.organizacion.comun.ReglaNegocioException;
import cl.turnojusto.organizacion.empresa.Empresa;
import cl.turnojusto.organizacion.empresa.EmpresaRepository;
import cl.turnojusto.organizacion.region.RegionRepository;
import cl.turnojusto.organizacion.sucursal.Sucursal;
import cl.turnojusto.organizacion.sucursal.SucursalRepository;
import cl.turnojusto.organizacion.sucursal.SucursalRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Alta atómica de empresa + sucursal + administrador inicial. */
@Service
public class PlataformaService {

    private final EmpresaRepository empresas;
    private final SucursalRepository sucursales;
    private final RegionRepository regiones;
    private final ClienteEmpleados empleados;

    public PlataformaService(EmpresaRepository empresas, SucursalRepository sucursales, RegionRepository regiones,
                             ClienteEmpleados empleados) {
        this.empresas = empresas;
        this.sucursales = sucursales;
        this.regiones = regiones;
        this.empleados = empleados;
    }

    @Transactional
    public AltaResponse alta(AltaPlataformaRequest req, String tokenOperador, String oidOperador) {
        String correo = req.correoContacto().trim().toLowerCase();
        Empresa empresa = new Empresa(req.rut().trim().toUpperCase(), req.razonSocial().trim(), correo);
        empresa.actualizar(req.razonSocial().trim(), blanco(req.nombreFantasia()), correo, blanco(req.telefono()));
        empresa.auditar(oidOperador);
        empresas.save(empresa);

        SucursalRequest s = req.sucursal();
        if (!regiones.existsById(s.regionCodigo())) {
            throw new ReglaNegocioException("La región no existe");
        }
        Sucursal sucursal = new Sucursal(empresa.getId());
        sucursal.definir(s.codigo(), s.nombre(), s.direccion(), s.comuna(), s.regionCodigo(), s.horaApertura(),
                s.horaCierre());
        sucursal.auditar(oidOperador);
        sucursales.save(sucursal);

        AltaPlataformaRequest.Administrador a = req.administrador();
        empleados.crearAdministrador(tokenOperador, new AdministradorInicial(empresa.getId(), sucursal.getId(),
                a.rut().trim().toUpperCase(), a.nombres().trim(), a.apellidos().trim(), a.correo().trim().toLowerCase()));
        return new AltaResponse(empresa.getId(), sucursal.getId());
    }

    private static String blanco(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
