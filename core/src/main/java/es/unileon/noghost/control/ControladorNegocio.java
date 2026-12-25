package es.unileon.noghost.control;

import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.persistencia.ServicioDAO;
import java.util.List;
import java.util.Objects;

/**
 * Controlador GRASP del catálogo de servicios: las vistas piden aquí y no usan el DAO (MVC).
 *
 * <p>Es el mínimo para la Fase 0; el RF-08 lo completará.
 */
public class ControladorNegocio {

    private final ServicioDAO servicioDAO;

    /** Controlador que trabaja con el DAO real. */
    public ControladorNegocio() {
        this(new ServicioDAO());
    }

    /** Controlador que trabaja con el DAO indicado. */
    public ControladorNegocio(ServicioDAO servicioDAO) {
        this.servicioDAO = Objects.requireNonNull(servicioDAO);
    }

    /**
     * Servicios activos del catálogo.
     *
     * @throws PersistenciaException si no se puede consultar la base de datos
     */
    public List<Servicio> listarServiciosActivos() {
        // TODO: este try sobra cuando ServicioDAO herede del DAOBase de Jonatan, que ya traduce los errores SQL.
        try {
            return servicioDAO.listarActivos();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            // La única excepción comprobada de listarActivos es SQLException; se captura como
            // Exception porque el controlador no debe depender de java.sql.
            throw new PersistenciaException(
                    "No se pudieron listar los servicios activos de " + servicioDAO.destino(), e);
        }
    }
}
