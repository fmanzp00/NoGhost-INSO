package es.unileon.noghost.control;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.negocio.CatalogoServicios;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.AgendaDAO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.IntPredicate;
import java.util.logging.Logger;

/**
 * Controlador GRASP del catálogo de servicios (CU-08): las vistas piden aquí y no usan el DAO
 * (MVC).
 *
 * <p>Hasta que exista ServicioAuditoria, los cambios del catálogo solo quedan en el log.
 */
public class ControladorNegocio {

    private static final Logger LOG = Logger.getLogger("es.unileon.noghost");

    private final AgendaDAO agendaDAO;
    private final IntPredicate esMultiploDelTramo;

    /** Controlador que trabaja con el DAO real. */
    public ControladorNegocio() {
        this(new AgendaDAO());
    }

    /** Controlador que trabaja con el DAO indicado y admite cualquier duración. */
    public ControladorNegocio(AgendaDAO agendaDAO) {
        // TODO(PT0.J): usar ConfiguracionSistema.getInstancia()::esMultiploDelTramo
        this(agendaDAO, minutos -> true);
    }

    /**
     * Controlador que trabaja con el DAO y la regla de tramo indicados.
     *
     * @param esMultiploDelTramo dice si una duración en minutos encaja en el tramo de la agenda
     */
    public ControladorNegocio(AgendaDAO agendaDAO, IntPredicate esMultiploDelTramo) {
        this.agendaDAO = Objects.requireNonNull(agendaDAO);
        this.esMultiploDelTramo = Objects.requireNonNull(esMultiploDelTramo);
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
        // TODO(F2/Jonatan): ServicioAuditoria.registrar(...) (RF-17)
        LOG.info("Catálogo: servicio dado de alta");
        return nuevo;
    }

    /**
     * El servicio con ese identificador, tal como está guardado ahora.
     *
     * @throws ReglaNegocioException si ya no existe
     * @throws PersistenciaException si falla la base de datos
     */
    public Servicio obtenerServicio(long id) {
        return agendaDAO.buscarServicio(id).orElseThrow(
                () -> new ReglaNegocioException("El servicio ya no existe en el catálogo."));
    }

    /**
     * Modifica un servicio y lo guarda (CU-08, 3a). El nuevo precio no afecta a las citas ya
     * reservadas.
     *
     * @return el servicio modificado
     * @throws ReglaNegocioException si el servicio no existe o los datos incumplen alguna regla
     * @throws PersistenciaException si falla la base de datos
     */
    public Servicio modificarServicio(long id, String nombre, String descripcion,
            BigDecimal precio, int duracionMin, boolean activo) {
        Servicio modificado = cargarCatalogo()
                .modificarServicio(id, nombre, descripcion, precio, duracionMin, activo);
        agendaDAO.actualizarServicio(modificado);
        // TODO(F2/Jonatan): ServicioAuditoria.registrar(...) (RF-17)
        LOG.info(() -> "Catálogo: servicio modificado id=" + id);
        return modificado;
    }

    /**
     * Baja lógica de un servicio (CU-08, 3b y 3c): queda inactivo y nunca se borra, así que las
     * citas confirmadas se mantienen.
     *
     * <p>TODO(PT2/Erik): cuando exista la tabla de citas, avisar de cuántas citas futuras tiene.
     *
     * @throws ReglaNegocioException si el servicio no existe o ya está dado de baja
     * @throws PersistenciaException si falla la base de datos
     */
    public void desactivarServicio(Servicio s) {
        Servicio inactivo = cargarCatalogo().desactivarServicio(s.id());
        agendaDAO.actualizarServicio(inactivo);
        // TODO(F2/Jonatan): ServicioAuditoria.registrar(...) (RF-17)
        LOG.info(() -> "Catálogo: servicio dado de baja id=" + inactivo.id());
    }

    private CatalogoServicios cargarCatalogo() {
        return new CatalogoServicios(agendaDAO.listarServicios(), esMultiploDelTramo);
    }
}
