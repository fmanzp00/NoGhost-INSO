# Decorator

**Quién:** Jonatan · **Requisitos:** RF-22 ahora; RF-03 (recordatorios) y RF-32 (perdonar) lo usan después · **Paquete:** PT3.J

## El problema en NoGhost

Una regla del ERS dice que **todo aviso va al panel de la app y, si el cliente tiene Telegram vinculado, también a Telegram**. Nunca solo a Telegram.

Si `AvisadorCliente` lo resolviera con `if` (¿tiene Telegram?, ¿está configurado el bot?, ¿falló el envío?), esa lógica se repetiría en cada sitio que avisa: cambios de cita, recordatorios, penalizaciones perdonadas... Y añadir otro canal (por ejemplo, correo) obligaría a tocar todos esos `if`.

## La solución

Cada canal es una **capa** que envuelve a la anterior. Todas tienen el mismo método `enviar(Notificacion)`, así que quien avisa no sabe cuántas capas hay.

| Papel del patrón | Clase (paquete `mensajeria`) | Qué hace |
| --- | --- | --- |
| Component | `Notificador` (interfaz) | `enviar(Notificacion)` |
| ConcreteComponent | `NotificadorPanel` | Guarda el aviso en la tabla `notificacion` (el panel «Avisos») |
| Decorator | `DecoradorNotificador` (abstracta) | Guarda el `Notificador` envuelto y le pasa `enviar` |
| ConcreteDecorator | `DecoradorTelegram` | Manda el texto por Telegram y luego llama al envuelto |
| Client | `AvisadorCliente` | Monta las capas según el cliente y llama a `enviar` |

```java
// AvisadorCliente.crearNotificador(c):
Notificador panel = new NotificadorPanel(notificacionDAO);
return chats.chatDe(c)
        .filter(chat -> !chat.isBlank())
        .<Notificador>map(chat -> new DecoradorTelegram(panel, canal, chat))
        .orElse(panel);
```

Sin Telegram, el notificador es solo el panel. Con Telegram, es el panel envuelto por `DecoradorTelegram`. En los dos casos se llama igual: `crearNotificador(cliente).enviar(aviso)`.

`DecoradorTelegram.enviar` primero intenta Telegram y **siempre** termina con `super.enviar(n)`, que pasa el aviso al panel. Así se cumple la regla del ERS aunque Telegram falle.

## En el diseño

Diagrama de clases (figura 32, «Decorator: canales de las notificaciones»):

![Decorator en el diagrama de clases](img/decorator-dcd.png)

Diagrama de colaboración de `actualizar(e)` en `AvisadorCliente` (figura 10, CU-22): el paso 2.1.2 crea `tg` envolviendo a `panel`, el 2.2 llama a `enviar(n)`, el 2.2.3 lo deja en la cola de Telegram y el 2.2.1 lo pasa al panel.

![Colaboración de avisar al cliente](img/decorator-colaboracion-avisar.png)

**Cambios respecto al diseño:**

- `CanalMensajeria` es la interfaz de Erik: `enviar(String destinatario, String texto)` y `estaDisponible()`, en vez de `enviarMensaje(long chatId, texto)`.
- `AvisadorCliente` recibe un `BuscadorChat` para saber el chat de Telegram del cliente; hasta que esté la vinculación de RF-18 no hay chats (`SIN_CHATS`).
- `DecoradorTelegram` recibe el `chatId` en el constructor.
- El panel se lee con el record `AvisoDelPanel`.

## Los tests que lo demuestran

`AvisadorClienteTest`:

- `sinChatVinculadoSoloAvisaAlPanel` y `conChatVinculadoAvisaATelegramYAlPanel`.
- `siTelegramFallaElAvisoQuedaEnElPanel` y `siTelegramNoEstaConfiguradoSoloAvisaAlPanel`.
- `unChatEnBlancoCuentaComoSinVincular` y `sinVinculacionTodaviaNadieRecibeTelegram`.
- `elDecoradorMandaATelegramYLuegoPasaElAvisoAlQueEnvuelve`.

`ColaSalidaTest`: `conChatElAvisoVaAlPanelYALaCola` y `siNoSePuedeEncolarElAvisoQuedaIgualmenteEnElPanel`.

## Qué pasaría sin él

- Un `if` por canal en cada sitio que avisa, repetido en RF-03, RF-22 y RF-32.
- Un canal nuevo (correo) obligaría a tocar todos esos sitios. Con Decorator basta una clase `DecoradorCorreo` y una línea en `crearNotificador`.
- Sería fácil olvidar el panel en algún sitio y romper la regla «nunca solo Telegram».

## Sus inconvenientes y cómo los controlamos

- **El orden de las capas importa:** el panel va siempre en el centro y Telegram fuera, así el panel se guarda pase lo que pase. Un test comprueba que el decorador llama al envuelto.
- **Un fallo de Telegram no debe perder el aviso:** `DecoradorTelegram` captura `IntegracionException` y `PersistenciaException`, lo anota en el log y sigue al panel.
- **Más objetos pequeños:** cuesta más ver de un vistazo qué hace un aviso. Por eso solo `crearNotificador` monta las capas.
