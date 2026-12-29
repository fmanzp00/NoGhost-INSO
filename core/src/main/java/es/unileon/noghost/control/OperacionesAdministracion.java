package es.unileon.noghost.control;

import es.unileon.noghost.reservas.Cita;

/**
 * Contrato de operaciones de administración sobre penalizaciones y citas (RF-32, CU-32),
 * diseñado para que el Proxy RBAC pueda envolver la implementación real sin modificarla.
 */
public interface OperacionesAdministracion {

    /**
     * Perdona una penalización por causa mayor: cambia la cita a {@code Cancelada sin cargo},
     * anula la penalización pendiente asociada y publica el evento para auditoría.
     *
     * @param idCita        identificador de la cita afectada
     * @param justificacion motivo obligatorio de la causa mayor
     * @return la cita actualizada en estado {@code Cancelada sin cargo}
     */
    Cita perdonar(long idCita, String justificacion);
}
