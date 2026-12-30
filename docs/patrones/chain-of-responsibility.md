# Cadena de responsabilidad (Chain of Responsibility)

**Quién:** Erik · **Requisitos:** RF-16 (horarios/turnos) y RF-29 (aforo) ahora; RF-42, RF-20 y RF-35 añaden eslabones después · **Paquete:** PT1.E

## El problema en NoGhost

Antes de confirmar una reserva hay que comprobar varias reglas independientes: que el profesional esté en turno y sin ausencias (`RF-16`), que no se supere el aforo de puestos simultáneos del local (`RF-29`), y más adelante que el cliente no tenga inasistencias pendientes (`PT2.J`), que no esté en lista negra (`RF-20`) o que se respete la antelación mínima (`RF-35`).

Si todas esas comprobaciones viviesen en un único `if/else` dentro de `ControladorReservas`, cada requisito nuevo obligaría a modificar el controlador y las reglas quedarían acopladas entre sí.

## La solución

Cada regla es un eslabón independiente que extiende `ValidadorReserva`. Los eslabones se encadenan con `enlazar(ValidadorReserva)` y `validar(ReservaBuilder)` detiene la cadena con `ReglaNegocioException` en cuanto falla una comprobación.

| Papel del patrón | Clase (paquete `reservas`) | Qué hace |
| --- | --- | --- |
| Handler | `ValidadorReserva` | Define `enlazar(siguiente)` y la plantilla `validar(ReservaBuilder)` que delega en `comprobar` y continúa al siguiente eslabón |
| ConcreteHandler | `ValidadorTurno` | Comprueba que el profesional tiene turno sin pausa ni ausencia y está libre en la franja (`RF-16`) |
| ConcreteHandler | `ValidadorAforo` | Comprueba que el número de citas simultáneas no supera los puestos activos del local (`RF-29`) |
| Client | `ControladorReservas` | Monta la cadena y llama a `validadores.validar(builder)` antes de persistir la cita |

```java
ValidadorReserva cadena = new ValidadorTurno(disponibilidad);
cadena.enlazar(new ValidadorAforo(disponibilidad));
cadena.validar(builder);
```

Añadir una nueva regla (`ValidadorInasistencias`, `ValidadorListaNegra`, `ValidadorAntelacion`) consiste únicamente en crear una subclase de `ValidadorReserva` y enlazarla en la cadena sin tocar los validadores existentes.

## En el diseño

Diagrama de clases (figuras 9 y 29, «Chain of Responsibility: validación de reservas») y diagrama de colaboración de `CU-43` (figura 2).

## Los tests que lo demuestran

`ValidadorReservaTest`:

- `laCadenaRechazaUnaFranjaFueraDeTurno`: `ValidadorTurno` rechaza franjas fuera del horario, en pausa o en ausencia del profesional.
- `laCadenaRechazaCuandoElAforoEstaCompleto`: `ValidadorAforo` rechaza la reserva si los puestos activos están llenos.
- `nuevoValidadorNoCambiaLosDemas`: demuestra que al enlazar un eslabón nuevo al final de la cadena se ejecutan todos los anteriores y el nuevo sin modificar `ValidadorTurno` ni `ValidadorAforo`.

## Qué pasaría sin él

- `ControladorReservas` crecería con cada regla nueva y tres personas distintas tendrían que editar el mismo método en paralelo.
- Sería más difícil probar cada regla de validación por separado y combinarlas de forma distinta según el caso de uso (por ejemplo, reserva presencial vs. cliente).

## Sus inconvenientes y cómo los controlamos

- **El orden de los eslabones importa:** se colocan primero las validaciones más específicas y baratas (`ValidadorTurno`) y después las de capacidad global (`ValidadorAforo`), cubiertas por tests.
- **Condiciones de carrera tras validar:** la cadena valida antes de insertar para dar un mensaje claro inmediato, y `CitaDAO.insertarSiHayAforo` vuelve a verificar bajo transacción `FOR UPDATE` en MariaDB para impedir dobles reservas concurrentes.
