# Singleton

**Quién:** Jonatan · **Requisitos:** RF-01, RF-44 y RF-41 (y RF-40 más adelante) · **Paquetes:** PT0.J y PT1.J

## El problema en NoGhost

La aplicación necesita **exactamente una** de tres cosas:

- **La configuración** (`.env` y variables de entorno): se lee una vez al arrancar.
- **La fuente de conexiones a MariaDB**: todos los DAO tienen que usar la misma, y la misma transacción en curso.
- **La sesión del usuario que ha entrado**: la pantalla de login la abre, la barra superior muestra quién es, el botón «Cerrar sesión» la vacía, y más adelante la reserva de Erik, la agenda de Fernando y el `ProxyAdministracion` preguntan por sus permisos.

Si cada pantalla creara su propia sesión, una podría creer que ha entrado un administrador y otra que no hay nadie. Tras «Cerrar sesión», otra vista seguiría con el usuario dentro, que es justo lo que prohíbe CU-44.

## La solución

Constructor no público, un atributo estático `instancia` y un `getInstancia()` sincronizado que la crea la primera vez que se pide (inicialización perezosa):

```java
public static synchronized SesionUsuario getInstancia() {
    if (instancia == null) {
        instancia = new SesionUsuario(Clock.systemDefaultZone());
    }
    return instancia;
}
```

| Clase (paquete) | Qué guarda | Quién la usa |
| --- | --- | --- |
| `ConfiguracionSistema` (`comunes`) | Variables de entorno y `.env` | `GestorConexiones`, `ConfiguracionLog`, `ControladorAcceso` (`PAYMENT_MODE`) |
| `GestorConexiones` (`comunes`) | La fuente de conexiones y la transacción del hilo | `DAOBase` y, a través de ella, todos los DAO |
| `SesionUsuario` (`usuarios`) | El usuario conectado, los permisos de su rol y la última actividad | `ControladorAcceso` y `VistaPrincipal`; después, el resto de la app |

`ServicioAuditoria`, el cuarto Singleton del diseño, llega con RF-17 en PT2.J.

**`SesionUsuario` solo es Singleton en la app de escritorio.** En el bot de Telegram hablan muchos clientes a la vez, así que no hay una sesión única: cada chat vinculado identifica a su cliente.

## En el diseño

Diagrama de clases (figura 34, «Singleton: conexiones, sesión, configuración y auditoría»):

![Singleton en el diagrama de clases](img/singleton-dcd.png)

Diagrama de colaboración de `iniciarSesion` (figura 20): el paso 3 obtiene la sesión única y el 4 la inicia con el usuario.

![Colaboración de iniciarSesion](img/singleton-colaboracion-login.png)

**Cambios respecto al diseño:** `iniciar(u)` recibe también los permisos del rol (`iniciar(u, permisos)`), y el constructor es de paquete en vez de privado, para que los tests creen instancias con un reloj fijo o con otra configuración.

## Los tests que lo demuestran

- `SesionUsuarioTest.laSesionEsUnicaEnLaAplicacion`: `getInstancia()` devuelve siempre el mismo objeto.
- `ConfiguracionSistemaTest.esSingletonGetInstanciaDevuelveSiempreLaMisma` y `GestorConexionesTest.esSingletonGetInstanciaDevuelveSiempreElMismo`.
- `ControladorAccesoTest.cerrarSesionOlvidaAlUsuario`: al cerrar sesión, la sesión única queda vacía para todas las pantallas.

## Qué pasaría sin él

- Cada vista con su propia sesión: la ventana principal no sabría quién ha entrado, y cerrar sesión en una pantalla no la cerraría en las demás.
- Cada DAO leería el `.env` y montaría su propia fuente de conexiones, y una transacción no podría abarcar dos DAO.

## Sus inconvenientes y cómo los controlamos

- **Es estado global y cuesta probarlo:** el constructor de paquete deja a los tests crear instancias propias, y `ControladorAcceso` recibe la sesión por su constructor, así que sus tests usan DAO falsos sin base de datos.
- **Hilos:** el login se comprueba en un hilo aparte para no congelar la ventana, así que `getInstancia()` y los métodos de `SesionUsuario` son `synchronized`.
