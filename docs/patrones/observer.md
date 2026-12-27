# Observer

**Quién:** Jonatan · **Requisitos:** RF-17 ahora; RF-02, RF-04, RF-15 y RF-22 lo usan después · **Paquete:** PT2.J

## El problema en NoGhost

Cuando una cita cambia (se crea, se cancela, se mueve, el cliente no se presenta...), tienen que pasar **varias cosas a la vez**:

- **Auditoría (RF-17):** queda apuntado quién lo hizo y cuándo.
- **Aviso al cliente (RF-22):** en el panel de la app y por Telegram.
- **Agenda en tiempo real (RF-15):** la ventana del local se refresca sola.

Si el controlador que cancela la cita llamara uno a uno a la auditoría, a los avisos y a la agenda, cada controlador (`ControladorCitas`, `ControladorAgenda`, `ControladorReservas`...) tendría que conocerlos a todos. Añadir un efecto nuevo obligaría a tocar todos los controladores, y olvidarse de uno dejaría un cambio sin auditar.

## La solución

El controlador **publica un evento** y no sabe quién lo escucha. Cada interesado se **suscribe** una vez y hace lo suyo cuando llega el evento.

| Papel del patrón | Clase (paquete `reservas`) | Qué hace |
| --- | --- | --- |
| Subject | `PublicadorEventos` | `suscribir`, `desuscribir` y `notificar(EventoCita)` a todos los suscritos |
| Observer | `ObservadorCita` (interfaz) | `actualizar(EventoCita)` |
| ConcreteObserver | `AuditoriaDeCitas` | Apunta `CITA_CANCELADA`, `CITA_NO_ASISTIDA`... en `ServicioAuditoria` |
| Evento | `EventoCita` (record) + `TipoEvento` | Qué pasó, qué cita, de qué cliente, si fue el local y el motivo |

```java
// Quien cambia la cita, después de guardarla:
PublicadorEventos.getInstancia().notificar(
        new EventoCita(TipoEvento.CANCELADA, cita.getId(), cliente, false, null));
```

`getInstancia()` devuelve un publicador compartido que **ya trae suscrita la auditoría**: así ningún cambio de cita se queda sin registrar, aunque nadie se acuerde de suscribirla.

Los siguientes observadores se suscribirán sin tocar ningún controlador: `AvisadorCliente` (RF-22, F3, con Decorator) y `ModeloAgenda` (RF-15, Fernando). `GestorHuecosLiberados` (RF-26) queda fuera del alcance.

## En el diseño

Diagrama de clases (figura 26, «Observer: efectos de un cambio en una cita»):

![Observer en el diagrama de clases](img/observer-dcd.png)

Diagrama de colaboración de `confirmarCancelacion` (figura 7): el paso 6 crea el `EventoCita`, el 7 lo publica y el 7.1 lo entrega a cada observador.

![Colaboración de confirmarCancelacion](img/observer-colaboracion-cancelar.png)

**Cambios respecto al diseño:**

- `EventoCita` lleva el **id de la cita** en vez de la `Cita` entera, porque `Cita` llegó después (#12). Quien necesite la cita la lee por su id. Tampoco lleva `franjaOfrecida`, que solo usaba RF-26.
- La auditoría escucha a través de `AuditoriaDeCitas`, en `reservas`, en vez de que `ServicioAuditoria` implemente `ObservadorCita`: así `usuarios` no depende de `reservas` y no hay ciclo entre paquetes.
- `PublicadorEventos` tiene una instancia compartida (`getInstancia()`) y además un constructor público para que los tests usen uno vacío.

## Los tests que lo demuestran

`PublicadorEventosTest`:

- `cadaObservadorSuscritoRecibeElEvento` y `losObservadoresRecibenEnElOrdenEnQueSeSuscribieron`.
- `unObservadorDesuscritoYaNoRecibeNada` y `suscribirDosVecesElMismoNoDuplicaLosAvisos`.
- `siUnObservadorFallaLosDemasLoRecibenIgual`.
- `elPublicadorCompartidoEsSiempreElMismoYTraeLaAuditoria`.

`AuditoriaDeCitasTest`: `unaCancelacionDelClienteQuedaAuditadaASuNombre`, `unaInasistenciaMarcadaPorElLocalQuedaANombreDelEmpleado` y `cadaEventoDejaSuPropioRegistro`.

## Qué pasaría sin él

- Cada controlador tendría que llamar a la auditoría, a los avisos y a la agenda: mucho acoplamiento y código repetido.
- RF-22 y RF-15 obligarían a modificar todos los controladores que cambian citas, con el riesgo de olvidar alguno.

## Sus inconvenientes y cómo los controlamos

- **Si un observador falla, no debe romper el resto:** `notificar` captura el error, lo anota en el log y sigue con los demás. La cita ya está guardada; un aviso fallido no la deshace.
- **El orden no es evidente:** los observadores reciben el evento en el orden en que se suscribieron, y un test lo comprueba.
- **Hilos:** la lista es una `CopyOnWriteArrayList`, así que se puede suscribir o desuscribir mientras se notifica (por ejemplo, desde el hilo del bot).
- **Se notifica después de guardar:** si se publicara antes y el guardado fallara, se auditaría y avisaría de un cambio que no existe.
