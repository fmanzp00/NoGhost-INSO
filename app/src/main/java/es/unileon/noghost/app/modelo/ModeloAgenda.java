package es.unileon.noghost.app.modelo;

import es.unileon.noghost.control.CitaAgenda;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Modelo observable de la agenda (MVC): guarda las citas del periodo y avisa de sus cambios a
 * quien escuche la lista, sin conocer las vistas.
 *
 * <p>La operación {@code actualizar(EventoCita)} del diagrama de clases entra en F2/F3 con el
 * patrón Observer.
 */
public class ModeloAgenda {

    private static final Comparator<CitaAgenda> POR_INICIO =
            Comparator.comparing(CitaAgenda::inicio);

    private final ObservableList<CitaAgenda> citas = FXCollections.observableArrayList();

    /** Las citas cargadas; se puede escuchar para saber cuándo cambian. */
    public ObservableList<CitaAgenda> getCitas() {
        return citas;
    }

    /** Sustituye todas las citas por las indicadas, ordenadas por inicio. */
    public void cargar(List<CitaAgenda> nuevas) {
        citas.setAll(nuevas.stream().sorted(POR_INICIO).toList());
    }

    /**
     * Actualiza una sola cita: la que tenga su mismo identificador se sustituye en su posición; si
     * no hay ninguna, se añade en su orden cronológico.
     */
    public void refrescar(CitaAgenda c) {
        for (int i = 0; i < citas.size(); i++) {
            if (citas.get(i).id() == c.id()) {
                citas.set(i, c);
                return;
            }
        }
        int posicion = 0;
        while (posicion < citas.size() && !citas.get(posicion).inicio().isAfter(c.inicio())) {
            posicion++;
        }
        citas.add(posicion, c);
    }

    /** Las citas de cada día del rango, ambos extremos incluidos; los días sin citas también. */
    public SortedMap<LocalDate, List<CitaAgenda>> porDia(LocalDate desde, LocalDate hasta) {
        SortedMap<LocalDate, List<CitaAgenda>> dias = new TreeMap<>();
        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            dias.put(dia, new ArrayList<>());
        }
        citas.stream()
                .sorted(POR_INICIO)
                .filter(c -> dias.containsKey(c.dia()))
                .forEach(c -> dias.get(c.dia()).add(c));
        return dias;
    }

    /** Las citas de un día agrupadas por profesional. */
    public SortedMap<String, List<CitaAgenda>> porProfesional(LocalDate dia) {
        SortedMap<String, List<CitaAgenda>> profesionales = new TreeMap<>();
        citas.stream()
                .sorted(POR_INICIO)
                .filter(c -> c.dia().equals(dia))
                .forEach(c -> profesionales
                        .computeIfAbsent(c.profesional(), p -> new ArrayList<>())
                        .add(c));
        return profesionales;
    }
}
