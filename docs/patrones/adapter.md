# Adapter

**Quién:** Erik · **Requisitos:** RF-18 (vinculación Telegram) y RF-07 (reserva por Telegram); RF-22 (avisos de Jonatan) y RF-03 (recordatorios de Fernando) lo usan a través de `CanalMensajeria` · **Paquete:** PT3.E

## El problema en NoGhost

El núcleo (`core`) necesita enviar mensajes al cliente (avisos de cambios de cita, recordatorios y respuestas del bot) sin depender de la Bot API HTTP de Telegram, del formato JSON ni del token del bot. Si `core` llamase directamente a Telegram, `AvisadorCliente` y los tests dependerían de Internet, la app de escritorio necesitaría conocer el token y cambiar de proveedor obligaría a modificar la lógica de negocio.

## La solución

`CanalMensajeria` define en `core` la interfaz objetivo que consume todo el sistema (`enviar`, `enviarConOpciones`, `estaDisponible`). En el módulo `bot`, `CanalTelegram` actúa como **Adapter**: traduce esas llamadas a peticiones HTTP POST JSON contra la Bot API de Telegram (`/sendMessage`, `/getUpdates`) y convierte cualquier fallo de red o HTTP en `IntegracionException` sin exponer el token.

| Papel del patrón | Clase | Qué hace |
| --- | --- | --- |
| Target | `CanalMensajeria` (`core`, `mensajeria`) | Interfaz limpia de envío de mensajes usada por `DecoradorTelegram`, `ColaSalida`, `DespachadorBot` y tests |
| Adapter | `CanalTelegram` (`bot`, `bot`) | Implementa `CanalMensajeria`, adapta llamadas a la API HTTP de Telegram y lee actualizaciones (`getUpdates`) |
| Adaptee | Bot API de Telegram (`HttpClient` / `TransporteHttp`) | Servicio externo con protocolo HTTP/JSON propio (`chat_id`, `reply_markup`, `update_id`) |
| Client | `DespachadorBot`, `DecoradorTelegram` | Envían mensajes contra `CanalMensajeria` sin conocer Telegram |

```java
CanalMensajeria canal = new CanalTelegram(token);
despachador.atender(chatId, texto, canal);
```

Además, `ColaSalida` (en `core`, `RF-22`) implementa la misma interfaz `CanalMensajeria` para encolar avisos desde la app de escritorio, demostrando que varios adaptadores/canales conviven sin tocar a los clientes.

## En el diseño

Diagrama de clases (figuras 12 y 25, «Adapter: mensajería externa con Telegram») y casos de uso `CU-18` y `CU-07`.

**Cambios respecto al diseño:**

- `CanalTelegram` utiliza `java.net.http.HttpClient` estándar de Java 21 a través de una interfaz interna `TransporteHttp` en lugar de una librería pesada externa: evita conflictos en el JAR sombreado del bot y permite probar el 100 % del adaptador sin red.

## Los tests que lo demuestran

`CanalTelegramTest`, `DespachadorBotTest` y `FlujoReservasBotTest`:

- `enviaMensajeYOpcionesEscapandoJsonCorrectamente`: comprueba la traducción a `/sendMessage` y teclado `reply_markup`.
- `extraeActualizacionesDeGetUpdatesConTextoEscapado`: verifica el parseo de respuestas de Telegram.
- `convierteErroresHttpYDeRedEnIntegracionExceptionSinFiltrarElToken`: demuestra aislamiento de fallos y protección del secreto.
- `reservaYCancelacionPorChatUsanLosControladoresDeCore`: verifica el flujo completo `/reservar` y `/cancelar` reutilizando `ControladorReservas` y `ControladorCitasImpl`.

## Qué pasaría sin él

- El código de negocio (`AvisadorCliente`, recordatorios, controladores) quedaría acoplado a llamadas HTTP y JSON de Telegram.
- Probar avisos o el bot exigiría un token real y conexión a Internet en cada ejecución de `mvn verify`.

## Sus inconvenientes y cómo los controlamos

- **Un nivel adicional de indirección:** mínimo y compensado por poder inyectar canales falsos (`CanalConsola`, `ColaSalida` o un `TransporteHttp` en memoria) en los tests y en la app de escritorio.
- **Errores de red o caídas de Telegram:** el adaptador traduce todos los fallos a `IntegracionException` y `BotMain` aísla cada mensaje en un `try/catch` para que el bot nunca se caiga.
