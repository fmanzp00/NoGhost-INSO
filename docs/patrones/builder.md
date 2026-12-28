# Builder

**Quién:** Erik · **Requisitos:** RF-43 ahora; RF-07 (Telegram) y RF-42 (reserva presencial) lo reutilizan · **Paquete:** PT1.E

## El problema en NoGhost

Crear una `Cita` no ocurre en un único paso: el usuario elige primero el servicio, luego el profesional y el día para consultar disponibilidad, después la hora concreta y, en reserva presencial, queda constancia del empleado que la registra (`registradaPor`).

Si se pasasen todos esos parámetros de golpe a un constructor telescópico, cada canal (la app de escritorio, el bot de Telegram en conversación paso a paso y la reserva presencial del local) tendría que mantener sus propias variables sueltas y duplicar comprobaciones de servicio activo, coincidencia de duración, generación de código y cálculo del `precioAplicado`.

## La solución

`ReservaBuilder` encapsula el estado intermedio de la reserva y construye la `Cita` paso a paso, validando las invariantes de construcción antes de devolverla.

| Papel del patrón | Clase (paquete `reservas`) | Qué hace |
| --- | --- | --- |
| Builder | `ReservaBuilder` | Acumula `conServicio`, `conProfesional`, `enFranja`, `registradaPor`, calcula `calcularPrecio()` y crea la cita con `construir()` |
| Product | `Cita` | Entidad de reserva confirmada en estado `EstadoPendiente`, con su código, `precioAplicado` y `fechaCreacion` fijados |
| Director | `ControladorReservas` | Orquesta los pasos (`iniciarReserva`, `seleccionarServicio`, `seleccionarDia`, `seleccionarHora`, `confirmarReserva`) tanto para `VistaReserva` como para Telegram |

```java
Cita cita = new ReservaBuilder(cliente, Canal.ESCRITORIO, reloj)
        .conServicio(servicio)
        .conProfesional(profesional)
        .enFranja(franja)
        .construir();
```

`ReservaBuilder` recibe un `Clock` inyectado para fijar `fechaCreacion` y el prefijo anual del código (`NG-AAAA-XXXXXXXX`), de modo que los tests son deterministas.

## En el diseño

Diagrama de clases (figuras 9 y 28, «Builder: construcción paso a paso de una cita») y diagrama de colaboración de `CU-43` (figura 2).

**Cambios respecto al diseño:**

- `conCodigoPromocion` se incorpora cuando entre el requisito de promociones (fuera del Nivel 1); el campo ya existe en `Cita` y `cita.codigo_promocion` para no rehacer el esquema SQL.
- El constructor recibe `Clock` para permitir pruebas reproducibles sin depender de la hora del sistema.

## Los tests que lo demuestran

`ReservaBuilderTest`:

- `noConstruyeSiFaltaAlgunPasoObligatorio`: verifica que falla con `ReglaNegocioException` si falta el servicio, el profesional o la franja.
- `rechazaServicioInactivoODuracionIncompatibleConLaFranja`: evita construir citas incoherentes.
- `construyeCitaCompletaEnEstadoPendienteConPrecioYCodigoFijados`: comprueba el estado inicial `EstadoPendiente`, el precio en `Dinero`, el código y `registradaPor` opcional.

## Qué pasaría sin él

- Constructores largos con muchos parámetros nulos o duplicación de la lógica de ensamblado entre `VistaReserva`, el bot de Telegram (`RF-07`) y la reserva presencial (`RF-42`).
- Posibilidad de crear citas incompletas o con precio/duración desajustados respecto al servicio.

## Sus inconvenientes y cómo los controlamos

- **Más clases que un constructor directo:** queda justificado porque tres casos de uso distintos (`RF-43`, `RF-07`, `RF-42`) construyen citas en pasos sucesivos.
- **Builder reutilizado a medias:** `ControladorReservas.confirmarReserva()` limpia el builder en curso al confirmar y `descartarReservaEnCurso()` lo descarta si se cancela el asistente.
