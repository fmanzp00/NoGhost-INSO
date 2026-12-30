package es.unileon.noghost.usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.EstadoCuenta;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SesionUsuarioTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);

    private final RelojManual reloj = new RelojManual();
    private final SesionUsuario sesion = new SesionUsuario(reloj);

    private static Empleado empleado() {
        return new Empleado(2L, "Eva", "Empleada", "600000002", null, true, null,
                EstadoCuenta.ACTIVA, HOY);
    }

    private static Administrador administrador() {
        return new Administrador(1L, "Ana", "Admin", "600000001", null, true, null,
                EstadoCuenta.ACTIVA, HOY);
    }

    @Test
    void laSesionEsUnicaEnLaAplicacion() {
        assertSame(SesionUsuario.getInstancia(), SesionUsuario.getInstancia());
    }

    @Test
    void sinSesionNoHayUsuarioNiPermisos() {
        assertFalse(sesion.estaIniciada());
        assertFalse(sesion.tienePermiso("AGENDA_VER"));
        assertFalse(sesion.esAdministrador());
        assertTrue(sesion.getPermisos().isEmpty());
        assertThrows(IllegalStateException.class, sesion::getUsuario);
    }

    @Test
    void alIniciarGuardaElUsuarioYLosPermisosDeSuRol() {
        Empleado eva = empleado();

        sesion.iniciar(eva, Set.of("AGENDA_VER", "CITA_GESTIONAR"));

        assertTrue(sesion.estaIniciada());
        assertSame(eva, sesion.getUsuario());
        assertTrue(sesion.tienePermiso("AGENDA_VER"));
        assertFalse(sesion.tienePermiso("USUARIO_GESTIONAR"));
        assertFalse(sesion.esAdministrador());
    }

    @Test
    void soloElAdministradorEsAdministrador() {
        sesion.iniciar(administrador(), Set.of("USUARIO_GESTIONAR"));

        assertTrue(sesion.esAdministrador());
    }

    @Test
    void alCerrarOlvidaElUsuarioYSusPermisos() {
        sesion.iniciar(administrador(), Set.of("USUARIO_GESTIONAR"));

        sesion.cerrar();

        assertFalse(sesion.estaIniciada());
        assertFalse(sesion.tienePermiso("USUARIO_GESTIONAR"));
        assertThrows(IllegalStateException.class, sesion::getUsuario);
    }

    @Test
    void losPermisosNoSePuedenCambiarDesdeFuera() {
        sesion.iniciar(empleado(), Set.of("AGENDA_VER"));

        assertThrows(UnsupportedOperationException.class,
                () -> sesion.getPermisos().add("USUARIO_GESTIONAR"));
    }

    @Test
    void expiraTrasLosMinutosSinActividad() {
        sesion.iniciar(empleado(), Set.of());

        reloj.avanzar(Duration.ofMinutes(14));
        assertFalse(sesion.haExpirado(15));

        sesion.registrarActividad();
        reloj.avanzar(Duration.ofMinutes(14));
        assertFalse(sesion.haExpirado(15), "La actividad reinicia la cuenta");

        reloj.avanzar(Duration.ofMinutes(1));
        assertTrue(sesion.haExpirado(15));
    }

    @Test
    void sinSesionSiempreEstaExpirada() {
        assertTrue(sesion.haExpirado(15));
        assertEquals(Set.of(), sesion.getPermisos());
    }

    /** Reloj que solo avanza cuando el test lo dice. */
    private static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-12-27T09:00:00Z");

        void avanzar(Duration tiempo) {
            ahora = ahora.plus(tiempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Europe/Madrid");
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
