package es.unileon.noghost.reservas;

import es.unileon.noghost.comunes.FranjaHoraria;
import es.unileon.noghost.negocio.Servicio;
import es.unileon.noghost.negocio.Turno;
import es.unileon.noghost.usuarios.Empleado;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Calcula los huecos libres y comprueba turnos y aforo del establecimiento (DCD Fig. 9, RF-16 y RF-29).
 */
public class GestorDisponibilidad {

    public static final int TRAMO_MINUTOS_POR_DEFECTO = 30;

    private final FuenteDisponibilidad fuente;
    private final int duracionTramoMinutos;

    public GestorDisponibilidad(FuenteDisponibilidad fuente) {
        this(fuente, TRAMO_MINUTOS_POR_DEFECTO);
    }

    public GestorDisponibilidad(FuenteDisponibilidad fuente, int duracionTramoMinutos) {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente de disponibilidad es obligatoria.");
        }
        if (duracionTramoMinutos <= 0) {
            throw new IllegalArgumentException("La duración del tramo debe ser mayor que 0 minutos.");
        }
        this.fuente = fuente;
        this.duracionTramoMinutos = duracionTramoMinutos;
    }

    public int getAforo() {
        return fuente.obtenerAforo();
    }

    /** Comprueba que el empleado no está ausente ese día y tiene un turno que cubre la franja. */
    public boolean estaEnTurno(Empleado empleado, FranjaHoraria franja) {
        validarEmpleadoYFranja(empleado, franja);
        long idEmpleado = empleado.getId();
        boolean ausente = fuente.ausenciasDe(idEmpleado, franja.fecha()).stream()
                .anyMatch(ausencia -> ausencia.incluye(franja.fecha()));
        if (ausente) {
            return false;
        }
        return fuente.turnosDe(idEmpleado, franja.fecha().getDayOfWeek()).stream()
                .anyMatch(turno -> turno.cubre(franja));
    }

    /** Comprueba que el profesional no tiene ya otra cita activa solapada con esa franja. */
    public boolean profesionalLibre(Empleado empleado, FranjaHoraria franja) {
        return profesionalLibre(empleado, franja, null);
    }

    /**
     * Comprueba que el profesional no tiene otra cita activa solapada, ignorando opcionalmente
     * la cita que se está modificando (RF-35).
     */
    public boolean profesionalLibre(Empleado empleado, FranjaHoraria franja, Long idCitaExcluida) {
        validarEmpleadoYFranja(empleado, franja);
        return profesionalLibreEntre(
                empleado.getId(), franja, citasActivasSin(franja.fecha(), idCitaExcluida));
    }

    /** Comprueba que añadir una cita en esa franja no supera el aforo simultáneo del local. */
    public boolean hayAforo(FranjaHoraria franja) {
        return hayAforo(franja, null);
    }

    /**
     * Comprueba que no se supera el aforo simultáneo en esa franja, ignorando opcionalmente la
     * cita que se está modificando (RF-35).
     */
    public boolean hayAforo(FranjaHoraria franja, Long idCitaExcluida) {
        if (franja == null) {
            throw new IllegalArgumentException("La franja horaria es obligatoria.");
        }
        List<FranjaHoraria> ocupadas = citasActivasSin(franja.fecha(), idCitaExcluida).stream()
                .filter(Cita::ocupaHueco)
                .map(Cita::getFranja)
                .toList();
        return cabeEnAforo(franja, ocupadas, getAforo());
    }

    /** Devuelve todas las franjas libres del profesional en esa fecha para la duración del servicio. */
    public List<FranjaHoraria> huecosLibres(Servicio servicio, LocalDate fecha, Empleado empleado) {
        return huecosLibres(servicio, fecha, empleado, null);
    }

    /**
     * Devuelve todas las franjas libres del profesional en esa fecha ignorando opcionalmente la
     * cita que se está modificando (RF-35).
     */
    public List<FranjaHoraria> huecosLibres(
            Servicio servicio, LocalDate fecha, Empleado empleado, Long idCitaExcluida) {
        if (servicio == null || fecha == null || empleado == null || empleado.getId() == null) {
            throw new IllegalArgumentException("El servicio, la fecha y el empleado con id son obligatorios.");
        }
        int aforo = getAforo();
        if (!servicio.activo() || aforo <= 0) {
            return List.of();
        }
        long idEmpleado = empleado.getId();
        boolean ausente = fuente.ausenciasDe(idEmpleado, fecha).stream()
                .anyMatch(ausencia -> ausencia.incluye(fecha));
        if (ausente) {
            return List.of();
        }
        List<Turno> turnos = fuente.turnosDe(idEmpleado, fecha.getDayOfWeek()).stream()
                .sorted(Comparator.comparing(Turno::horaInicio))
                .toList();
        if (turnos.isEmpty()) {
            return List.of();
        }
        List<Cita> citasDelDia = citasActivasSin(fecha, idCitaExcluida);
        List<FranjaHoraria> franjasOcupadas = citasDelDia.stream()
                .filter(Cita::ocupaHueco)
                .map(Cita::getFranja)
                .toList();

        List<FranjaHoraria> huecos = new ArrayList<>();
        int duracionServicio = servicio.duracionMin();
        for (Turno turno : turnos) {
            LocalTime cursor = turno.horaInicio();
            while (true) {
                LocalDateTime inicioCandidato = LocalDateTime.of(fecha, cursor);
                LocalDateTime finCandidato = inicioCandidato.plusMinutes(duracionServicio);
                if (!finCandidato.toLocalDate().equals(fecha)
                        || finCandidato.toLocalTime().isAfter(turno.horaFin())) {
                    break;
                }
                FranjaHoraria candidata = new FranjaHoraria(inicioCandidato, finCandidato);
                if (turno.cubre(candidata)
                        && profesionalLibreEntre(idEmpleado, candidata, citasDelDia)
                        && cabeEnAforo(candidata, franjasOcupadas, aforo)) {
                    huecos.add(candidata);
                }
                LocalDateTime siguiente = inicioCandidato.plusMinutes(duracionTramoMinutos);
                if (!siguiente.toLocalDate().equals(fecha)) {
                    break;
                }
                cursor = siguiente.toLocalTime();
            }
        }
        return List.copyOf(huecos);
    }

    /**
     * Comprueba que en ningún instante dentro de {@code nueva} coinciden ya {@code aforo} o más
     * citas activas simultáneas. Reutilizado también por {@code CitaDAO.insertarSiHayAforo}.
     */
    public static boolean cabeEnAforo(FranjaHoraria nueva, List<FranjaHoraria> ocupadas, int aforo) {
        if (nueva == null || ocupadas == null) {
            throw new IllegalArgumentException("La franja y las ocupaciones no pueden ser nulas.");
        }
        if (aforo <= 0) {
            return false;
        }
        List<FranjaHoraria> solapadas = ocupadas.stream()
                .filter(nueva::seSolapaCon)
                .toList();
        if (solapadas.size() < aforo) {
            return true;
        }
        List<LocalDateTime> puntosCambio = new ArrayList<>();
        puntosCambio.add(nueva.inicio());
        for (FranjaHoraria f : solapadas) {
            if (f.inicio().isAfter(nueva.inicio()) && f.inicio().isBefore(nueva.fin())) {
                puntosCambio.add(f.inicio());
            }
        }
        for (LocalDateTime instante : puntosCambio) {
            long simultaneas = solapadas.stream()
                    .filter(f -> !instante.isBefore(f.inicio()) && instante.isBefore(f.fin()))
                    .count();
            if (simultaneas >= aforo) {
                return false;
            }
        }
        return true;
    }

    private List<Cita> citasActivasSin(LocalDate fecha, Long idCitaExcluida) {
        List<Cita> citas = fuente.citasActivasDelDia(fecha);
        if (idCitaExcluida == null) {
            return citas;
        }
        return citas.stream()
                .filter(c -> !Objects.equals(c.getId(), idCitaExcluida))
                .toList();
    }

    private static boolean profesionalLibreEntre(long idEmpleado, FranjaHoraria franja, List<Cita> citas) {
        return citas.stream()
                .filter(Cita::ocupaHueco)
                .filter(cita -> Objects.equals(cita.getProfesional().getId(), idEmpleado))
                .noneMatch(cita -> cita.getFranja().seSolapaCon(franja));
    }

    private static void validarEmpleadoYFranja(Empleado empleado, FranjaHoraria franja) {
        if (empleado == null || empleado.getId() == null) {
            throw new IllegalArgumentException("El profesional debe existir y tener id.");
        }
        if (franja == null) {
            throw new IllegalArgumentException("La franja horaria es obligatoria.");
        }
    }
}
