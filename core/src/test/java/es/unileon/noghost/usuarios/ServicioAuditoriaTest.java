package es.unileon.noghost.usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.comunes.PersistenciaException;
import es.unileon.noghost.persistencia.AuditoriaDAO;
import es.unileon.noghost.persistencia.AuditoriaDAOEnMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** El registro de auditoría: BD, fichero de log y quién hizo cada cosa. */
class ServicioAuditoriaTest {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-29T08:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final Administrador ANA = new Administrador(1L, "Ana", "Admin", "600000001",
            "admin@noghost.local", true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1));

    private final SesionUsuario sesion = new SesionUsuario(RELOJ);
    private final AuditoriaDAOEnMemoria registros = new AuditoriaDAOEnMemoria();
    private final ServicioAuditoria auditoria = new ServicioAuditoria(registros, sesion, RELOJ);

    private final Logger logAuditoria = Logger.getLogger("es.unileon.noghost.auditoria");
    private final List<String> lineas = new ArrayList<>();
    private final Handler captura = new Handler() {
        @Override
        public void publish(LogRecord registro) {
            lineas.add(registro.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void capturarLog() {
        logAuditoria.addHandler(captura);
    }

    @AfterEach
    void soltarLog() {
        logAuditoria.removeHandler(captura);
    }

    @Test
    void elServicioDeAuditoriaEsUnico() {
        assertSame(ServicioAuditoria.getInstancia(), ServicioAuditoria.getInstancia());
    }

    @Test
    void registraConElUsuarioDeLaSesionYLaHoraDelReloj() {
        sesion.iniciar(ANA, Set.of());

        auditoria.registrar("CIERRE_SESION", "usuario:1", RegistroAuditoria.CORRECTO);

        RegistroAuditoria registro = registros.ultimo();
        assertEquals(1L, registro.idEjecutor());
        assertEquals(LocalDateTime.of(2026, 12, 29, 9, 0), registro.fechaHora());
    }

    @Test
    void sinSesionElEjecutorQuedaVacio() {
        auditoria.registrar("INICIO_SESION", "usuario:desconocido", RegistroAuditoria.RECHAZADO);

        assertNull(registros.ultimo().idEjecutor());
    }

    @Test
    void unCambioGuardaElValorDeAntesElDeDespuesYElMotivo() {
        sesion.iniciar(ANA, Set.of());

        auditoria.registrarCambio("ROL_CAMBIADO", "usuario:7", "EMPLEADO", "ADMINISTRADOR",
                "Nueva encargada");

        RegistroAuditoria registro = registros.ultimo();
        assertEquals("EMPLEADO", registro.valorAnterior());
        assertEquals("ADMINISTRADOR", registro.valorNuevo());
        assertEquals("Nueva encargada", registro.justificacion());
        assertEquals(RegistroAuditoria.CORRECTO, registro.resultado());
    }

    @Test
    void laMismaEntradaVaTambienAlFicheroDeLog() {
        auditoria.registrarCambio(3L, "CITA_CANCELADA", "cita:12", null, "CANCELADA", null,
                RegistroAuditoria.CORRECTO);

        assertEquals(List.of("CITA_CANCELADA cita:12 por usuario 3: CORRECTO [null -> CANCELADA]"),
                lineas);
    }

    @Test
    void siLaBaseDeDatosFallaQuedaEnElLogYNoInterrumpeNada() {
        AuditoriaDAO caido = new AuditoriaDAO() {
            @Override
            public long insertar(RegistroAuditoria registro) {
                throw new PersistenciaException("BD caída");
            }
        };
        ServicioAuditoria sinBD = new ServicioAuditoria(caido, sesion, RELOJ);

        sinBD.registrar("INICIO_SESION", "usuario:1", RegistroAuditoria.CORRECTO);

        assertEquals(1, lineas.size());
        assertTrue(lineas.get(0).startsWith("INICIO_SESION usuario:1"));
    }

    @Test
    void losTextosMuyLargosSeRecortanAlTamanoDeLaColumna() {
        String largo = "x".repeat(ServicioAuditoria.MAXIMO_TEXTO + 50);

        auditoria.registrarCambio("CITA_MODIFICADA", "cita:1", largo, null, null);

        assertEquals(ServicioAuditoria.MAXIMO_TEXTO, registros.ultimo().valorAnterior().length());
    }
}
