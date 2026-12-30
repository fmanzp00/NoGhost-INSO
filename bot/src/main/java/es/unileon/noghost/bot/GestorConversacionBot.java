package es.unileon.noghost.bot;

import es.unileon.noghost.antighosting.Penalizacion;
import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.Dinero;
import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.comunes.ReglaNegocioException;
import es.unileon.noghost.control.ControladorCitasImpl;
import es.unileon.noghost.control.ControladorReservas;
import es.unileon.noghost.control.ControladorTelegram;
import es.unileon.noghost.control.DetalleCita;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.reservas.Cita;
import es.unileon.noghost.usuarios.Cliente;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Gestiona las conversaciones paso a paso del bot de Telegram para reservar ({@code /reservar},
 * RF-07 / CU-07) y cancelar ({@code /cancelar}, RF-04), reutilizando exactamente los mismos
 * {@link ControladorReservas} y {@link ControladorCitasImpl} que la aplicación de escritorio.
 */
public class GestorConversacionBot {

    private static final Locale ESPANOL = Locale.of("es", "ES");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ESPANOL);
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("HH:mm", ESPANOL);

    private final ControladorTelegram controladorTelegram;
    private final Supplier<ControladorReservas> fabricaReservas;
    private final ControladorCitasImpl controladorCitas;
    private final Clock reloj;

    private final Map<String, EstadoReserva> reservasActivas = new ConcurrentHashMap<>();
    private final Map<String, EstadoCancelacion> cancelacionesActivas = new ConcurrentHashMap<>();

    public GestorConversacionBot(
            ControladorTelegram controladorTelegram,
            Supplier<ControladorReservas> fabricaReservas,
            ControladorCitasImpl controladorCitas,
            Clock reloj) {
        this.controladorTelegram = Objects.requireNonNull(controladorTelegram, "controladorTelegram");
        this.fabricaReservas = Objects.requireNonNull(fabricaReservas, "fabricaReservas");
        this.controladorCitas = Objects.requireNonNull(controladorCitas, "controladorCitas");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    /** Inicia el flujo paso a paso de {@code /reservar} (RF-07, CU-07). */
    public String iniciarReserva(MensajeEntrada mensaje) {
        String chatId = mensaje.chatId();
        limpiarConversacion(chatId);
        Cliente cliente = requerirCliente(chatId);

        ControladorReservas controlador = fabricaReservas.get();
        controlador.iniciarReserva(cliente, Canal.TELEGRAM);
        List<Servicio> servicios = controlador.listarServiciosActivos();
        if (servicios.isEmpty()) {
            controlador.descartarReservaEnCurso();
            throw new ReglaNegocioException("No hay servicios activos disponibles en este momento.");
        }

        EstadoReserva estado = new EstadoReserva(controlador, servicios);
        reservasActivas.put(chatId, estado);
        return listarServicios(servicios);
    }

    /** Inicia el flujo de {@code /cancelar} mostrando las citas cancelables del cliente. */
    public String iniciarCancelacion(MensajeEntrada mensaje) {
        String chatId = mensaje.chatId();
        limpiarConversacion(chatId);
        Cliente cliente = requerirCliente(chatId);

        ControladorReservas consulta = fabricaReservas.get();
        List<Cita> pendientes = consulta.verMisCitas(cliente).stream()
                .filter(Cita::permiteCancelar)
                .toList();
        if (pendientes.isEmpty()) {
            return "No tienes citas pendientes que se puedan cancelar.";
        }

        EstadoCancelacion estado = new EstadoCancelacion(pendientes);
        cancelacionesActivas.put(chatId, estado);
        return listarCitasCancelables(pendientes);
    }

    /** Lista todas las citas del cliente vinculado ({@code /citas}). */
    public String listarMisCitas(MensajeEntrada mensaje) {
        Cliente cliente = requerirCliente(mensaje.chatId());
        List<Cita> citas = fabricaReservas.get().verMisCitas(cliente);
        if (citas.isEmpty()) {
            return "Todavía no tienes citas registradas. Usa /reservar para pedir una.";
        }
        StringBuilder sb = new StringBuilder("Tus citas:\n");
        for (Cita c : citas) {
            sb.append("- ").append(c.getCodigo())
                    .append(" · ").append(FORMATO_FECHA.format(c.getFranja().fecha()))
                    .append(' ').append(FORMATO_HORA.format(c.getFranja().horaInicio()))
                    .append(" · ").append(c.getServicio().nombre())
                    .append(" con ").append(c.getProfesional().getNombre())
                    .append(" (").append(c.getEstado().getNombre()).append(")\n");
        }
        return sb.toString().strip();
    }

    /** Atiende una respuesta de texto libre dentro de una conversación activa de reserva o cancelación. */
    public String continuarConversacion(MensajeEntrada mensaje) {
        String chatId = mensaje.chatId();
        String texto = mensaje.textoRaw().strip();
        if (texto.isEmpty()) {
            return null;
        }
        if (reservasActivas.containsKey(chatId)) {
            return avanzarReserva(chatId, reservasActivas.get(chatId), texto);
        }
        if (cancelacionesActivas.containsKey(chatId)) {
            return avanzarCancelacion(chatId, cancelacionesActivas.get(chatId), texto);
        }
        return null;
    }

    /** Descarta cualquier conversación pendiente del chat (al desvincular o iniciar otra orden). */
    public void limpiarConversacion(String chatId) {
        EstadoReserva previa = reservasActivas.remove(chatId);
        if (previa != null) {
            previa.controlador.descartarReservaEnCurso();
        }
        cancelacionesActivas.remove(chatId);
    }

    private String avanzarReserva(String chatId, EstadoReserva estado, String texto) {
        if (esCancelacionUsuario(texto)) {
            limpiarConversacion(chatId);
            return "Reserva cancelada. No se ha guardado ninguna cita.";
        }
        return switch (estado.paso) {
            case SERVICIO -> elegirServicio(estado, texto);
            case PROFESIONAL -> elegirProfesional(estado, texto);
            case FECHA -> elegirFecha(estado, texto);
            case HORA -> elegirHora(estado, texto);
            case CONFIRMAR -> confirmarReserva(chatId, estado, texto);
        };
    }

    private String elegirServicio(EstadoReserva estado, String texto) {
        int indice = leerIndice(texto, estado.servicios.size());
        Servicio servicio = estado.servicios.get(indice);
        estado.controlador.seleccionarServicio(servicio.id());
        estado.servicio = servicio;
        estado.profesionales = estado.controlador.listarProfesionalesActivos();
        if (estado.profesionales.isEmpty()) {
            throw new ReglaNegocioException("No hay profesionales disponibles ahora mismo.");
        }
        estado.paso = PasoReserva.PROFESIONAL;
        StringBuilder sb = new StringBuilder("Servicio elegido: ").append(servicio.nombre())
                .append(".\nElige un profesional (escribe el número):\n");
        for (int i = 0; i < estado.profesionales.size(); i++) {
            sb.append(i + 1).append(". ").append(estado.profesionales.get(i).getNombreCompleto()).append('\n');
        }
        sb.append("Escribe NO para cancelar.");
        return sb.toString();
    }

    private String elegirProfesional(EstadoReserva estado, String texto) {
        int indice = leerIndice(texto, estado.profesionales.size());
        estado.profesional = estado.profesionales.get(indice);
        estado.paso = PasoReserva.FECHA;
        return "Profesional: " + estado.profesional.getNombreCompleto()
                + ".\nIndica la fecha (dd/MM/yyyy, «hoy» o «mañana»). Escribe NO para cancelar.";
    }

    private String elegirFecha(EstadoReserva estado, String texto) {
        LocalDate fecha = parsearFecha(texto, LocalDate.now(reloj));
        List<FranjaHoraria> huecos = estado.controlador.seleccionarDia(fecha, estado.profesional.getId());
        if (huecos.isEmpty()) {
            return "No hay horas disponibles el " + FORMATO_FECHA.format(fecha)
                    + ". Indica otra fecha (dd/MM/yyyy) o escribe NO para cancelar.";
        }
        estado.huecos = huecos;
        estado.paso = PasoReserva.HORA;
        StringBuilder sb = new StringBuilder("Horas libres el ")
                .append(FORMATO_FECHA.format(fecha)).append(" (escribe el número):\n");
        for (int i = 0; i < huecos.size(); i++) {
            FranjaHoraria f = huecos.get(i);
            sb.append(i + 1).append(". ")
                    .append(FORMATO_HORA.format(f.horaInicio()))
                    .append(" - ").append(FORMATO_HORA.format(f.horaFin())).append('\n');
        }
        sb.append("Escribe NO para cancelar.");
        return sb.toString();
    }

    private String elegirHora(EstadoReserva estado, String texto) {
        int indice = leerIndice(texto, estado.huecos.size());
        FranjaHoraria franja = estado.huecos.get(indice);
        estado.controlador.seleccionarHora(franja);
        estado.franja = franja;
        estado.paso = PasoReserva.CONFIRMAR;

        Dinero precio = estado.controlador.calcularPrecioActual();
        StringBuilder sb = new StringBuilder("Resumen de tu reserva:\n")
                .append("- Servicio: ").append(estado.servicio.nombre()).append('\n')
                .append("- Profesional: ").append(estado.profesional.getNombreCompleto()).append('\n')
                .append("- Fecha y hora: ").append(FORMATO_FECHA.format(franja.fecha()))
                .append(' ').append(FORMATO_HORA.format(franja.horaInicio()))
                .append(" - ").append(FORMATO_HORA.format(franja.horaFin())).append('\n')
                .append("- Precio: ").append(precio).append('\n');
        if (estado.controlador.faltaMenosDe24Horas(franja)) {
            sb.append("Aviso: faltan menos de 24 h; cancelarla supondría un 50 % de recargo.\n");
        }
        sb.append("Condiciones: cancelar >= 24 h (0 %), < 24 h (50 %), no asistir (75 %).\n")
                .append("Responde SI para confirmar o NO para cancelar.");
        return sb.toString();
    }

    private String confirmarReserva(String chatId, EstadoReserva estado, String texto) {
        if (!esConfirmacion(texto)) {
            return "Responde SI para confirmar la reserva o NO para cancelar.";
        }
        Cita creada = estado.controlador.confirmarReserva();
        reservasActivas.remove(chatId);
        return "Reserva confirmada.\nCódigo: " + creada.getCodigo() + "\n"
                + creada.getServicio().nombre() + " el "
                + FORMATO_FECHA.format(creada.getFranja().fecha()) + " a las "
                + FORMATO_HORA.format(creada.getFranja().horaInicio()) + " ("
                + creada.getPrecioAplicado() + ").";
    }

    private String avanzarCancelacion(String chatId, EstadoCancelacion estado, String texto) {
        if (esCancelacionUsuario(texto)) {
            cancelacionesActivas.remove(chatId);
            return "Operación cancelada. Tus citas siguen intactas.";
        }
        if (estado.elegida == null) {
            int indice = leerIndice(texto, estado.pendientes.size());
            Cita cita = estado.pendientes.get(indice);
            DetalleCita detalle = controladorCitas.consultarDetalle(cita.getId());
            estado.elegida = detalle;
            String costeTexto = detalle.costeSiCancela().esPositivo()
                    ? "Faltan menos de 24 h: cancelar conlleva un " + detalle.porcentajeSiCancela()
                            + " (" + detalle.costeSiCancela() + ")."
                    : "Quedan 24 h o más: cancelar no tiene coste (0 €).";
            return "¿Confirmas cancelar la cita " + cita.getCodigo() + " (" + cita.getServicio().nombre()
                    + ", " + FORMATO_FECHA.format(cita.getFranja().fecha()) + " "
                    + FORMATO_HORA.format(cita.getFranja().horaInicio()) + ")?\n"
                    + costeTexto + "\nResponde SI para cancelar la cita o NO para mantenerla.";
        }
        if (!esConfirmacion(texto)) {
            return "Responde SI para cancelar la cita o NO para mantenerla.";
        }
        Cita cita = estado.elegida.cita();
        Optional<Penalizacion> penalizacion =
                controladorCitas.confirmarCancelacion(cita.getId(), false, null);
        cancelacionesActivas.remove(chatId);
        return penalizacion
                .map(p -> "Cita " + cita.getCodigo() + " cancelada. Se ha registrado una penalización del "
                        + p.getPorcentaje() + " (" + p.getImporteDinero() + ").")
                .orElse("Cita " + cita.getCodigo() + " cancelada sin coste.");
    }

    private Cliente requerirCliente(String chatId) {
        return controladorTelegram.clienteVinculado(chatId)
                .orElseThrow(() -> new ReglaNegocioException(
                        "Primero debes vincular tu cuenta con /login <correo o teléfono> <contraseña>."));
    }

    private static String listarServicios(List<Servicio> servicios) {
        StringBuilder sb = new StringBuilder("Elige un servicio (escribe el número):\n");
        for (int i = 0; i < servicios.size(); i++) {
            Servicio s = servicios.get(i);
            sb.append(i + 1).append(". ").append(s.nombre())
                    .append(" · ").append(s.duracionMin()).append(" min · ")
                    .append(Dinero.euros(s.precio())).append('\n');
        }
        sb.append("Escribe NO para cancelar.");
        return sb.toString();
    }

    private static String listarCitasCancelables(List<Cita> citas) {
        StringBuilder sb = new StringBuilder("Elige la cita que quieres cancelar (escribe el número):\n");
        for (int i = 0; i < citas.size(); i++) {
            Cita c = citas.get(i);
            sb.append(i + 1).append(". ").append(c.getCodigo())
                    .append(" · ").append(FORMATO_FECHA.format(c.getFranja().fecha()))
                    .append(' ').append(FORMATO_HORA.format(c.getFranja().horaInicio()))
                    .append(" · ").append(c.getServicio().nombre()).append('\n');
        }
        sb.append("Escribe NO para salir.");
        return sb.toString();
    }

    private static int leerIndice(String texto, int maximo) {
        try {
            int numero = Integer.parseInt(texto.strip());
            if (numero >= 1 && numero <= maximo) {
                return numero - 1;
            }
        } catch (NumberFormatException ignored) {
            // Se notifica abajo con un mensaje claro para el usuario.
        }
        throw new ReglaNegocioException("Elige un número entre 1 y " + maximo + " (o escribe NO para cancelar).");
    }

    private static LocalDate parsearFecha(String texto, LocalDate hoy) {
        String limpio = texto.strip().toLowerCase(ESPANOL);
        if ("hoy".equals(limpio)) {
            return hoy;
        }
        if ("mañana".equals(limpio) || "manana".equals(limpio)) {
            return hoy.plusDays(1);
        }
        try {
            return LocalDate.parse(texto.strip(), FORMATO_FECHA);
        } catch (DateTimeParseException e) {
            throw new ReglaNegocioException("Formato de fecha no válido. Usa dd/MM/yyyy (por ejemplo 30/12/2026), «hoy» o «mañana».");
        }
    }

    private static boolean esConfirmacion(String texto) {
        String limpio = texto.strip().toLowerCase(ESPANOL);
        return "si".equals(limpio) || "sí".equals(limpio);
    }

    private static boolean esCancelacionUsuario(String texto) {
        String limpio = texto.strip().toLowerCase(ESPANOL);
        return "no".equals(limpio) || "salir".equals(limpio);
    }

    private enum PasoReserva {
        SERVICIO, PROFESIONAL, FECHA, HORA, CONFIRMAR
    }

    private static final class EstadoReserva {
        final ControladorReservas controlador;
        final List<Servicio> servicios;
        PasoReserva paso = PasoReserva.SERVICIO;
        Servicio servicio;
        List<es.unileon.noghost.usuarios.Empleado> profesionales;
        es.unileon.noghost.usuarios.Empleado profesional;
        List<FranjaHoraria> huecos;
        FranjaHoraria franja;

        EstadoReserva(ControladorReservas controlador, List<Servicio> servicios) {
            this.controlador = controlador;
            this.servicios = servicios;
        }
    }

    private static final class EstadoCancelacion {
        final List<Cita> pendientes;
        DetalleCita elegida;

        EstadoCancelacion(List<Cita> pendientes) {
            this.pendientes = pendientes;
        }
    }
}
