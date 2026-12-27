package es.unileon.noghost.reservas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.unileon.noghost.comunes.Canal;
import es.unileon.noghost.comunes.EstadoCuenta;
import es.unileon.noghost.usuarios.Cliente;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** El patrón Observer: el publicador reparte cada evento entre sus observadores. */
class PublicadorEventosTest {

    private static final Cliente CARLOS = new Cliente(3L, "Carlos", "Cliente", "600000003",
            "cliente@noghost.local", true, null, EstadoCuenta.ACTIVA, LocalDate.of(2026, 12, 1),
            Canal.ESCRITORIO, false);
    private static final EventoCita CANCELADA =
            new EventoCita(TipoEvento.CANCELADA, 12L, CARLOS, false, null);

    private final PublicadorEventos publicador = new PublicadorEventos();

    @Test
    void cadaObservadorSuscritoRecibeElEvento() {
        List<EventoCita> primero = new ArrayList<>();
        List<EventoCita> segundo = new ArrayList<>();
        publicador.suscribir(primero::add);
        publicador.suscribir(segundo::add);

        publicador.notificar(CANCELADA);

        assertEquals(List.of(CANCELADA), primero);
        assertEquals(List.of(CANCELADA), segundo);
    }

    @Test
    void unObservadorDesuscritoYaNoRecibeNada() {
        List<EventoCita> recibidos = new ArrayList<>();
        ObservadorCita observador = recibidos::add;
        publicador.suscribir(observador);

        publicador.desuscribir(observador);
        publicador.notificar(CANCELADA);

        assertTrue(recibidos.isEmpty());
    }

    @Test
    void suscribirDosVecesElMismoNoDuplicaLosAvisos() {
        List<EventoCita> recibidos = new ArrayList<>();
        ObservadorCita observador = recibidos::add;

        publicador.suscribir(observador);
        publicador.suscribir(observador);
        publicador.notificar(CANCELADA);

        assertEquals(1, recibidos.size());
    }

    @Test
    void siUnObservadorFallaLosDemasLoRecibenIgual() {
        List<EventoCita> recibidos = new ArrayList<>();
        publicador.suscribir(evento -> {
            throw new IllegalStateException("fallo a propósito");
        });
        publicador.suscribir(recibidos::add);

        publicador.notificar(CANCELADA);

        assertEquals(List.of(CANCELADA), recibidos);
    }

    @Test
    void losObservadoresRecibenEnElOrdenEnQueSeSuscribieron() {
        List<String> orden = new ArrayList<>();
        publicador.suscribir(e -> orden.add("auditoría"));
        publicador.suscribir(e -> orden.add("avisos"));
        publicador.suscribir(e -> orden.add("agenda"));

        publicador.notificar(CANCELADA);

        assertEquals(List.of("auditoría", "avisos", "agenda"), orden);
    }

    @Test
    void elPublicadorCompartidoEsSiempreElMismoYTraeLaAuditoria() {
        PublicadorEventos compartido = PublicadorEventos.getInstancia();

        assertSame(compartido, PublicadorEventos.getInstancia());
        assertTrue(compartido.numeroDeObservadores() >= 1);
    }
}
