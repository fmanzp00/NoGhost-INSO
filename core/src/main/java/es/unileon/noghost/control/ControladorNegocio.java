package es.unileon.noghost.control;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.CatalogoServicios;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.AgendaDAO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Controlador GRASP del catálogo de servicios (CU-08): las vistas piden aquí y no usan el DAO
 * (MVC).
 *
 * <p>TODO: registrar la auditoría (CU-17) cuando exista ServicioAuditoria (Jonatan).
 */
public class ControladorNegocio {

    private final AgendaDAO agendaDAO;

    /** Controlador que trabaja con el DAO real. */
    public ControladorNegocio() {
        this(new AgendaDAO());
    }

    /** Controlador que trabaja con el DAO indicado. */
    public ControladorNegocio(AgendaDAO agendaDAO) {
        this.agendaDAO = Objects.requireNonNull(agendaDAO);
    }

    /**
     * Todos los servicios del catálogo, activos e inactivos.
     *
     * @throws PersistenciaException si no se puede consultar la base de datos
     */
    public List<Servicio> abrirCatalogo() {
        return cargarCatalogo().getServicios();
    }

    /**
     * Servicios activos del catálogo.
     *
     * @throws PersistenciaException si no se puede consultar la base de datos
     */
    public List<Servicio> listarServiciosActivos() {
        return cargarCatalogo().getActivos();
    }

    /**
     * Da de alta un servicio y lo guarda.
     *
     * @return el servicio creado (con identificador 0: se conoce al volver a abrir el catálogo)
     * @throws ReglaNegocioException si los datos incumplen alguna regla del catálogo
     * @throws PersistenciaException si falla la base de datos
     */
    public Servicio crearServicio(String nombre, String descripcion, BigDecimal precio,
            int duracionMin, boolean activo) {
        Servicio nuevo = cargarCatalogo()
                .crearServicio(nombre, descripcion, precio, duracionMin, activo);
        agendaDAO.guardarServicio(nuevo);
        return nuevo;
    }

    private CatalogoServicios cargarCatalogo() {
        return new CatalogoServicios(agendaDAO.listarServicios());
    }
}
