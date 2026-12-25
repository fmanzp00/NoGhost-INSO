package es.unileon.noghost.control;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Doble en memoria de ControladorCitas para pruebas. */
public class ControladorCitasFalso implements ControladorCitas {

    private final List<CitaPendiente> citas;
    private final List<CitaPendiente> canceladas = new ArrayList<>();
    private CitaPendiente seleccionada;

    public ControladorCitasFalso(List<CitaPendiente> citas) {
        if (citas == null) {
            throw new IllegalArgumentException("Falta la lista de citas.");
        }
        this.citas = List.copyOf(citas);
    }

    @Override
    public List<CitaPendiente> verCitasPendientes(long idCliente) {
        return citas.stream()
                .filter(cita -> cita.idCliente() == idCliente && !canceladas.contains(cita))
                .toList();
    }

    @Override
    public CitaPendiente seleccionarCita(long idCita) {
        seleccionada = citas.stream()
                .filter(cita -> cita.id() == idCita && !canceladas.contains(cita))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe ninguna cita pendiente con id " + idCita + "."));
        return seleccionada;
    }

    @Override
    public void confirmarCancelacion() {
        if (seleccionada == null) {
            throw new IllegalStateException("Selecciona una cita antes de cancelarla.");
        }
        canceladas.add(seleccionada);
        seleccionada = null;
    }

    public List<CitaPendiente> getCanceladas() {
        return Collections.unmodifiableList(canceladas);
    }
}
