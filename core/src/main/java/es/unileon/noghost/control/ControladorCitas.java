package es.unileon.noghost.control;

import java.util.List;

/**
 * Contrato extraído del controlador de citas (DCD Fig. 19); lo implementa Erik en PT2.E.
 * El resto de operaciones (confirmarModificacion, valorar, descargarComprobante, exportarICS)
 * se añaden con sus casos de uso.
 */
public interface ControladorCitas {

    List<CitaPendiente> verCitasPendientes(long idCliente);

    CitaPendiente seleccionarCita(long idCita);

    void confirmarCancelacion();
}
