package es.unileon.noghost.control;

import es.unileon.noghost.antighosting.Penalizacion;
import java.util.List;
import java.util.Optional;

/**
 * Contrato del controlador de citas (DCD Fig. 19; RF-04 cancelación y RF-02 inasistencia).
 */
public interface ControladorCitas {

    List<CitaPendiente> verCitasPendientes(long idCliente);

    CitaPendiente seleccionarCita(long idCita);

    void confirmarCancelacion();

    /**
     * Cancela la cita indicada aplicando la política Anti-Ghosting cuando la cancela el cliente
     * (RF-04, CU-04).
     */
    default Optional<Penalizacion> confirmarCancelacion(long idCita, boolean porLocal, String motivo) {
        seleccionarCita(idCita);
        confirmarCancelacion();
        return Optional.empty();
    }

    /**
     * Marca la cita como no asistida y aplica la penalización del 75 % (RF-02, CU-02).
     */
    default Optional<Penalizacion> confirmarInasistencia(long idCita, String motivo) {
        throw new UnsupportedOperationException("Operación no soportada por esta implementación.");
    }
}
