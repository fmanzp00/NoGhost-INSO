package es.unileon.noghost.pagos;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import java.math.BigDecimal;

/**
 * Contrato de cobros, extraído de la Fachada (DCD Figs. 14 y 31); la implementación real llega en el paso 2.
 * Las operaciones de RF-05 (necesitaGarantia, iniciarRegistroTarjeta, completarRegistroTarjeta)
 * y RF-49 (devolverPenalizacion) se añaden cuando se implementen.
 */
public interface ServicioCobros {

    void cobrarPenalizacion(Penalizacion p);

    CobroPresencial registrarCobroPresencial(Cliente c, Cita cita, BigDecimal recibido, Empleado e);

    BigDecimal deudaDe(Cliente c);
}
