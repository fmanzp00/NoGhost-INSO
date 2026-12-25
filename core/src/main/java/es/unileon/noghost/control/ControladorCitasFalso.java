package es.unileon.noghost.control;

import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Doble en memoria de ControladorCitas para pruebas. */
public class ControladorCitasFalso implements ControladorCitas {

    private final List<Cita> citas;
    private final List<Cita> canceladas = new ArrayList<>();
    private Cita seleccionada;

    public ControladorCitasFalso(List<Cita> citas) {
        if (citas == null) {
            throw new IllegalArgumentException("Falta la lista de citas.");
        }
        this.citas = List.copyOf(citas);
    }

    @Override
    public List<Cita> verCitasPendientes(Cliente c) {
        if (c == null) {
            throw new IllegalArgumentException("Falta el cliente.");
        }
        return citas.stream()
                .filter(cita -> cita.getCliente().getId() == c.getId() && !canceladas.contains(cita))
                .toList();
    }

    @Override
    public Cita seleccionarCita(long idCita) {
        seleccionada = citas.stream()
                .filter(cita -> cita.getId() == idCita && !canceladas.contains(cita))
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

    public List<Cita> getCanceladas() {
        return Collections.unmodifiableList(canceladas);
    }
}
