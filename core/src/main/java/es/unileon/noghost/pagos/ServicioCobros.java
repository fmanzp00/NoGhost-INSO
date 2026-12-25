package es.unileon.noghost.pagos;

import es.unileon.noghost.antighosting.Penalizacion;
import java.math.BigDecimal;

/**
 * Contrato de cobros, extraído de la Fachada (DCD Figs. 14 y 31); la implementación real llega en el paso 2.
 * Las operaciones de RF-05 (necesitaGarantia, iniciarRegistroTarjeta, completarRegistroTarjeta)
 * y RF-49 (devolverPenalizacion) se añaden cuando se implementen.
 * Firmas provisionales con ids y BigDecimal hasta que entren Cliente, Cita, Empleado y Dinero;
 * la implementación real cargará la cita por su id.
 */
public interface ServicioCobros {

    void cobrarPenalizacion(Penalizacion p);

    CobroPresencial registrarCobroPresencial(long idCliente, long idCita, BigDecimal recibido, long idEmpleado);

    BigDecimal deudaDe(long idCliente);
}
