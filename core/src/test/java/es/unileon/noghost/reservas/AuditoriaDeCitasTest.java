package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertEquals;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import es.unileon.noghost.usuarios.Cliente;
import es.unileon.noghost.usuarios.Empleado;
import es.unileon.noghost.usuarios.RegistroAuditoria;
import es.unileon.noghost.usuarios.ServicioAuditoria;
import es.unileon.noghost.usuarios.SesionUsuario;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Cada cambio de cita publicado deja su registro de auditoría (RF-17). */
class AuditoriaDeCitasTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-29T08:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate HOY = LocalDate.of(2026, 12, 29);
    private static final Cliente CARLOS = new Cliente(3L, "Carlos", "Cliente", "600000003",
            null, false, null, EstadoCuenta.ACTIVA, HOY, Canal.TELEGRAM, false);
    private static final Empleado EVA = new Empleado(2L, "Eva", "Empleada", "600000002",
            "empleado@noghost.local", true, null, EstadoCuenta.ACTIVA, HOY);

    private final SesionUsuario sesion = SesionUsuario.getInstancia();
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final PublicadorEventos publicador = new PublicadorEventos();

    @BeforeEach
    void suscribirLaAuditoria() {
        sesion.cerrar();
        ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ) {
        };
        publicador.suscribir(new AuditoriaDeCitas(auditoria, sesion));
    }

    @AfterEach
    void sinSesion() {
        sesion.cerrar();
    }

    @Test
    void unaCancelacionDelClienteQuedaAuditadaASuNombre() {
        publicador.notificar(new EventoCita(TipoEvento.CANCELADA, 12L, CARLOS, false, null));

        RegistroAuditoria registro = registros.ultimo();
        assertEquals("CITA_CANCELADA", registro.tipoAccion());
        assertEquals("cita:12", registro.entidadAfectada());
        assertEquals(3L, registro.idEjecutor());
        assertEquals("CANCELADA", registro.valorNuevo());
        assertEquals(RegistroAuditoria.CORRECTO, registro.resultado());
    }

    @Test
    void unaInasistenciaMarcadaPorElLocalQuedaANombreDelEmpleado() {
        sesion.iniciar(EVA, Set.of("AGENDA_VER"));

        publicador.notificar(new EventoCita(TipoEvento.NO_ASISTIDA, 15L, CARLOS, true,
                "No se presentó"));

        RegistroAuditoria registro = registros.ultimo();
        assertEquals("CITA_NO_ASISTIDA", registro.tipoAccion());
        assertEquals(2L, registro.idEjecutor());
        assertEquals("No se presentó", registro.justificacion());
    }

    @Test
    void cadaEventoDejaSuPropioRegistro() {
        for (TipoEvento tipo : TipoEvento.values()) {
            publicador.notificar(new EventoCita(tipo, 20L, CARLOS, false, null));
        }

        assertEquals(TipoEvento.values().length, registros.registros.size());
    }
}
