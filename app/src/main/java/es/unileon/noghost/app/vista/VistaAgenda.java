package es.unileon.noghost.app.vista;

import es.unileon.noghost.app.modelo.ModeloAgenda;
import es.unileon.noghost.control.CitaAgenda;
import es.unileon.noghost.control.CitasDeEjemplo;
import es.unileon.noghost.control.ControladorAgenda;
import es.unileon.noghost.control.ModoAgenda;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.collections.ListChangeListener;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Controlador de la vista {@code agenda.fxml}: calendario de día y semana (RF-33, CU-33).
 *
 * <p>Pide las citas a {@link ControladorAgenda} en un hilo aparte, las deja en
 * {@link ModeloAgenda} y se redibuja cuando el modelo cambia. La vista de día tiene una columna
 * por profesional y la de semana, una por día.
 */
public class VistaAgenda {

    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter DIA_LARGO =
            DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter CABECERA_DIA =
            DateTimeFormatter.ofPattern("EEE dd/MM", ESPANOL);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    private static final LocalTime APERTURA = LocalTime.of(8, 0);
    private static final LocalTime CIERRE = LocalTime.of(21, 0);
    private static final int MINUTOS_TRAMO = 30;
    private static final int TRAMOS =
            (int) Duration.between(APERTURA, CIERRE).toMinutes() / MINUTOS_TRAMO;
    private static final double ALTO_TRAMO = 36;

    private static final String SIN_CITAS = "No hay citas en este periodo.";
    private static final String AVISO_EJEMPLO =
            "Datos de ejemplo: las citas reales llegarán con la reserva (PT1.E).";

    @FXML
    private GridPane calendario;
    @FXML
    private ToggleButton botonDia;
    @FXML
    private ToggleButton botonSemana;
    @FXML
    private DatePicker selectorFecha;
    @FXML
    private Label etiquetaPeriodo;
    @FXML
    private Label etiquetaEstado;

    private final Clock reloj = Clock.systemDefaultZone();
    // TODO(PT1.E): cambiar CitasDeEjemplo por CitaDAO.
    private final ControladorAgenda controladorAgenda =
            new ControladorAgenda(new CitasDeEjemplo(reloj));
    private final ModeloAgenda modelo = new ModeloAgenda();

    private ModoAgenda modo = ModoAgenda.SEMANA;
    private LocalDate fecha = LocalDate.now(reloj);
    /** Última consulta lanzada: las respuestas de las anteriores se descartan. */
    private Task<List<CitaAgenda>> consultaActual;

    @FXML
    private void initialize() {
        selectorFecha.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate valor) {
                return valor == null ? "" : FECHA.format(valor);
            }

            @Override
            public LocalDate fromString(String texto) {
                // El campo no es editable: la fecha solo se elige en el calendario emergente.
                return selectorFecha.getValue();
            }
        });
        selectorFecha.setValue(fecha);
        modelo.getCitas().addListener(
                (ListChangeListener<CitaAgenda>) cambio -> mostrar(modelo.getCitas()));
        recargar();
    }

    /** Redibuja el calendario y el texto de estado con las citas indicadas. */
    public void mostrar(List<CitaAgenda> citas) {
        dibujar();
        mostrarEstado(citas);
    }

    @FXML
    private void cambiarModo() {
        // Pulsar el botón ya activo lo desmarca: siempre tiene que quedar uno.
        ModoAgenda elegido = botonDia.isSelected() ? ModoAgenda.DIA
                : botonSemana.isSelected() ? ModoAgenda.SEMANA : modo;
        botonDia.setSelected(elegido == ModoAgenda.DIA);
        botonSemana.setSelected(elegido == ModoAgenda.SEMANA);
        if (elegido != modo) {
            modo = elegido;
            recargar();
        }
    }

    @FXML
    private void anterior() {
        irA(modo.desplazar(fecha, -1));
    }

    @FXML
    private void hoy() {
        irA(LocalDate.now(reloj));
    }

    @FXML
    private void siguiente() {
        irA(modo.desplazar(fecha, 1));
    }

    @FXML
    private void elegirFecha() {
        LocalDate elegida = selectorFecha.getValue();
        if (elegida != null && !elegida.equals(fecha)) {
            irA(elegida);
        }
    }

    private void irA(LocalDate nueva) {
        fecha = nueva;
        selectorFecha.setValue(nueva);
        recargar();
    }

    /** Pide las citas del periodo visible sin congelar la ventana. */
    private void recargar() {
        LocalDate desde = modo.desde(fecha);
        LocalDate hasta = modo.hasta(fecha);
        etiquetaPeriodo.setText(describirPeriodo(desde, hasta));
        dibujar();
        etiquetaEstado.setText("Cargando citas…");

        Task<List<CitaAgenda>> consulta = new Task<>() {
            @Override
            protected List<CitaAgenda> call() {
                return controladorAgenda.cambiarPeriodo(desde, hasta);
            }
        };
        consulta.setOnSucceeded(e -> {
            if (consulta == consultaActual) {
                modelo.cargar(consulta.getValue());
                // Si la lista no cambia (vacía antes y después) el modelo no avisa.
                mostrarEstado(modelo.getCitas());
            }
        });
        consulta.setOnFailed(e -> {
            if (consulta == consultaActual) {
                modelo.cargar(List.of());
                etiquetaEstado.setText("No se han podido cargar las citas.");
                ManejadorErrores.mostrar(consulta.getException(), this::recargar);
            }
        });
        consultaActual = consulta;

        Thread hilo = new Thread(consulta, "carga-agenda");
        hilo.setDaemon(true);
        hilo.start();
    }

    private String describirPeriodo(LocalDate desde, LocalDate hasta) {
        if (modo == ModoAgenda.SEMANA) {
            return "Semana del " + FECHA.format(desde) + " al " + FECHA.format(hasta);
        }
        String texto = DIA_LARGO.format(desde);
        return texto.substring(0, 1).toUpperCase(ESPANOL) + texto.substring(1);
    }

    private void mostrarEstado(List<CitaAgenda> citas) {
        String vacio = citas.isEmpty() ? SIN_CITAS + " " : "";
        // TODO(PT1.E): quitar el aviso cuando las citas salgan de CitaDAO.
        etiquetaEstado.setText(vacio + AVISO_EJEMPLO);
    }

    private void dibujar() {
        calendario.getChildren().clear();
        calendario.getColumnConstraints().clear();
        calendario.getRowConstraints().clear();
        dibujarHoras();

        if (modo == ModoAgenda.SEMANA) {
            int columna = 1;
            for (var dia : modelo.porDia(modo.desde(fecha), modo.hasta(fecha)).entrySet()) {
                dibujarColumna(columna++, CABECERA_DIA.format(dia.getKey()), dia.getValue());
            }
        } else {
            var profesionales = modelo.porProfesional(fecha);
            if (profesionales.isEmpty()) {
                dibujarColumna(1, "Sin citas", List.of());
            }
            int columna = 1;
            for (var profesional : profesionales.entrySet()) {
                dibujarColumna(columna++, profesional.getKey(), profesional.getValue());
            }
        }
    }

    /** Columna de la izquierda y filas de la rejilla; la fila 0 es la de cabeceras. */
    private void dibujarHoras() {
        calendario.getColumnConstraints().add(new ColumnConstraints(56));
        calendario.getRowConstraints().add(new RowConstraints());
        for (int tramo = 0; tramo < TRAMOS; tramo++) {
            RowConstraints fila = new RowConstraints();
            fila.setMinHeight(ALTO_TRAMO);
            calendario.getRowConstraints().add(fila);
            if (tramo % 2 == 0) {
                Label hora = new Label(HORA.format(APERTURA.plusMinutes(tramo * MINUTOS_TRAMO)));
                hora.getStyleClass().add("hora");
                hora.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                calendario.add(hora, 0, tramo + 1, 1, 2);
            }
        }
    }

    /**
     * Dibuja una columna. Las citas que se solapan comparten un mismo hueco, apiladas, para que
     * ninguna tape a otra.
     *
     * @param citas las de la columna, ordenadas por inicio
     */
    private void dibujarColumna(int columna, String titulo, List<CitaAgenda> citas) {
        // Ancho preferido 0 y mismo reparto del sobrante: todas las columnas quedan iguales.
        ColumnConstraints ancho = new ColumnConstraints(90, 0, Double.MAX_VALUE);
        ancho.setHgrow(Priority.ALWAYS);
        calendario.getColumnConstraints().add(ancho);

        Label cabecera = new Label(titulo);
        cabecera.getStyleClass().add("cabecera");
        cabecera.setMaxWidth(Double.MAX_VALUE);
        cabecera.setAlignment(Pos.CENTER);
        calendario.add(cabecera, columna, 0);
        for (int tramo = 0; tramo < TRAMOS; tramo++) {
            Region celda = new Region();
            celda.getStyleClass().add("celda");
            calendario.add(celda, columna, tramo + 1);
        }

        List<CitaAgenda> grupo = new ArrayList<>();
        int inicioGrupo = 0;
        int finGrupo = 0;
        for (CitaAgenda cita : citas) {
            int inicio = primerTramo(cita);
            if (!grupo.isEmpty() && inicio >= finGrupo) {
                dibujarGrupo(columna, grupo, inicioGrupo, finGrupo);
                grupo.clear();
            }
            if (grupo.isEmpty()) {
                inicioGrupo = inicio;
                finGrupo = tramoFinal(cita);
            } else {
                finGrupo = Math.max(finGrupo, tramoFinal(cita));
            }
            grupo.add(cita);
        }
        if (!grupo.isEmpty()) {
            dibujarGrupo(columna, grupo, inicioGrupo, finGrupo);
        }
    }

    private void dibujarGrupo(int columna, List<CitaAgenda> grupo, int inicio, int fin) {
        VBox hueco = new VBox(1);
        hueco.getStyleClass().add("hueco");
        for (CitaAgenda cita : grupo) {
            Label bloque = crearBloque(cita);
            VBox.setVgrow(bloque, Priority.ALWAYS);
            hueco.getChildren().add(bloque);
        }
        calendario.add(hueco, columna, inicio + 1, 1, fin - inicio);
    }

    private static Label crearBloque(CitaAgenda cita) {
        String texto = HORA.format(cita.inicio()) + " " + cita.servicio() + "\n"
                + cita.cliente() + " · " + cita.profesional();
        Label bloque = new Label(texto);
        bloque.getStyleClass().addAll("cita",
                "cita-" + cita.estado().name().toLowerCase(Locale.ROOT).replace('_', '-'));
        bloque.setMinWidth(0);
        bloque.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        bloque.setAlignment(Pos.TOP_LEFT);
        bloque.setTooltip(new Tooltip(texto + "\nEstado: " + cita.estado().nombre()));
        return bloque;
    }

    /** Tramo en el que empieza la cita; lo que cae fuera del horario se pega al borde. */
    private static int primerTramo(CitaAgenda cita) {
        long minutos = minutosDesdeApertura(cita, cita.inicio());
        return (int) Math.clamp(Math.floorDiv(minutos, MINUTOS_TRAMO), 0, TRAMOS - 1);
    }

    /** Tramo siguiente al último que ocupa la cita. */
    private static int tramoFinal(CitaAgenda cita) {
        long minutos = minutosDesdeApertura(cita, cita.fin());
        return (int) Math.clamp(Math.ceilDiv(minutos, MINUTOS_TRAMO),
                primerTramo(cita) + 1, TRAMOS);
    }

    private static long minutosDesdeApertura(CitaAgenda cita, LocalDateTime momento) {
        return Duration.between(cita.dia().atTime(APERTURA), momento).toMinutes();
    }
}
