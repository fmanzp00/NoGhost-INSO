# State

**Quién:** Erik · **Requisitos:** RF-04 (cancelación) y RF-02 (inasistencia) ahora; RF-32 (perdonar) y cobros lo amplían · **Paquete:** PT2.E

## El problema en NoGhost

Una `Cita` atraviesa cinco estados (`Pendiente`, `Completada`, `Cancelada`, `No asistido` y `Cancelada sin cargo`) y cada operación (`cancelar`, `marcarNoAsistido`, `completar`, `perdonar`, `cobrar`) solo es válida en determinados estados.

Si esas reglas se repartieran con `if` o `switch` por `ControladorCitas`, `ControladorAgenda` y `ControladorAdministracion`, habría lógica duplicada y el riesgo real de que un controlador permitiese cobrar una cita cancelada o volver a cancelar una cita ya cancelada.

## La solución

`Cita` delega sus transiciones en su objeto `EstadoCita` actual. La clase base `EstadoCita` rechaza por defecto cualquier operación con `ReglaNegocioException`, y cada uno de los cinco estados concretos (implementados además como **Singleton**) sobreescribe únicamente las transiciones que permite.

| Papel del patrón | Clase (paquete `reservas`) | Qué hace |
| --- | --- | --- |
| Context | `Cita` | Mantiene el estado actual y delega `cancelar()`, `marcarNoAsistido()`, `completar()`, `perdonar()` y `cobrar()`; solo concede `cambiarEstado(...)` con visibilidad de paquete |
| State | `EstadoCita` | Define las operaciones de ciclo de vida y las rechaza por defecto con `ReglaNegocioException` |
| ConcreteState (Singleton) | `EstadoPendiente` | Permite `cancelar`, `marcarNoAsistido`, `completar`, `perdonar` y `cobrar` |
| ConcreteState (Singleton) | `EstadoCancelada`, `EstadoNoAsistido` | Rechazan `cancelar`, `marcarNoAsistido`, `completar` y `cobrar`; solo permiten `perdonar` hacia `EstadoCanceladaSinCargo` |
| ConcreteState (Singleton) | `EstadoCompletada` | Permite `cobrar` y rechaza cambios de cancelación o inasistencia |
| ConcreteState (Singleton) | `EstadoCanceladaSinCargo` | Estado terminal: rechaza todas las transiciones |

```java
// Cita no contiene ningún switch sobre su estado:
public void cancelar() {
    estado.cancelar(this);
}
```

## En el diseño

Diagrama de clases (figuras 7 y 8, «State: ciclo de vida de una cita») y diagrama de colaboración de `confirmarCancelacion` (figura 7).

**Cambios respecto al diseño:**

- `EstadoCita` centraliza las operaciones rechazadas por defecto para evitar repetir la misma excepción en cada subclase concreta.
- Los cinco estados exponen `getNombre()` con los textos exactos que utiliza la base de datos y la agenda (`Pendiente`, `Completada`, `Cancelada`, `No asistido` y `Cancelada sin cargo`).

## Los tests que lo demuestran

`EstadoCitaTest` y `ControladorCitasImplTest`:

- `cobrarCitaCanceladaLanzaExcepcion`: intenta cobrar una cita en `EstadoCancelada` y comprueba `ReglaNegocioException`.
- `citaPendientePermiteTransicionesValidasYRechazaRepeticiones`: comprueba que cancelar dos veces o completar una cita cancelada lanza `ReglaNegocioException`.
- `cancelarYNoAsistidoPermitenPerdonarHaciaCanceladaSinCargo`: valida la transición preparada para `RF-32`.

## Qué pasaría sin él

- Varios `switch` repartidos entre controladores de escritorio, agenda y bot de Telegram, fáciles de desincronizar al añadir `RF-32` o reglas de cobro.
- Posibilidad de transiciones ilegales (cobrar una cita cancelada o marcar inasistencia sobre una ya completada).

## Sus inconvenientes y cómo los controlamos

- **Más clases que un `enum` plano:** son solo cinco estados cerrados y, al ser Singleton sin atributos mutables, no reservan memoria extra por cita.
- **Cambio de estado no autorizado desde fuera:** `Cita.cambiarEstado(EstadoCita)` tiene visibilidad de paquete, de forma que ningún controlador ni vista puede saltar las reglas del estado directamente.
