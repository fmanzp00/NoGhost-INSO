# NoGhost

**NoGhost** es un sistema de gestión de reservas para establecimientos del sector servicios, concretamente peluquerías y centros de estética. Su objetivo es reducir las citas a las que el cliente no se presenta sin avisar (*no-shows* o "ghosting"), recuperar los ingresos que se pierden por ellas y centralizar la gestión diaria del local.

Proyecto de la asignatura **Ingeniería del Software (INSO)**, Grado en Ingeniería Informática, Universidad de León. Grupo G20.

## ¿Qué hace?

- **Bot de Telegram para clientes:** registro, inicio de sesión (`/login`), consulta de disponibilidad, reserva y cancelación de citas, y recordatorios automáticos 24 h y 1 h antes.
- **Aplicación de escritorio Java (JavaFX, MVC) para el local:** agenda y calendario, catálogo de servicios, horarios de empleados, marcado de asistencias e inasistencias, cobros y caja, informes y auditoría.
- **Sistema Anti-Ghosting:** cancelar con 24 h o más de antelación no tiene coste, cancelar con menos de 24 h supone un recargo del 50 % y no presentarse, un 75 %. La deuda se acumula en el perfil del cliente y se cobra en el local.
- **Pago opcional:** se configura con la variable `PAYMENT_MODE`:
  - `off` (por defecto): sin pasarela, todo se cobra en el local.
  - `mock`: pasarela simulada, para pruebas y demostraciones.
  - `real`: Stripe (Sandbox). La tarjeta nunca se escribe en la app ni en Telegram, sino en la página segura de Stripe, y registrarla no conlleva ningún cargo.

El sistema no incluye ninguna página web propia. Funciona entero sin la pasarela de pago.

Roles: **Administrador**, **Empleado** y **Cliente**.

## Tecnologías

Java 21, JavaFX 21 (FXML), Maven multimódulo (`core`, `app` y `bot`), MariaDB 11.4, Docker Compose, Mailpit (correo de pruebas), Telegram Bot API y Stripe Sandbox (opcional). Tests con JUnit 5.

## Estado

**Fase 0 · Esqueleto andante:** la app de escritorio lista el catálogo de servicios de la base de datos. El estado de cada requisito está en [`docs/cumplimiento.md`](docs/cumplimiento.md).

## Requisitos

Probado en Ubuntu con VS Code.

| Herramienta | Versión | Cómo comprobarlo |
|---|---|---|
| Git | cualquiera reciente | `git --version` |
| JDK | 21 | `java -version` y `javac -version` |
| Maven | 3.8 o superior, usando el JDK 21 | `mvn -v` (la línea «Java version» debe decir 21) |
| Docker con Compose v2 | Docker Engine o Docker Desktop | `docker compose version` y `docker run --rm hello-world` sin `sudo` |

Git, el JDK y Maven:

```bash
sudo apt install -y git openjdk-21-jdk maven
```

Docker: sigue la [guía oficial para Ubuntu](https://docs.docker.com/engine/install/ubuntu/) y después permite usarlo sin `sudo` (cierra la sesión y vuelve a entrar para que tenga efecto):

```bash
sudo usermod -aG docker $USER
```

## Instalación

```bash
git clone https://github.com/fmanzp00/NoGhost-INSO.git
cd NoGhost-INSO
```

## Configuración

Copia la plantilla y rellena al menos las dos contraseñas:

```bash
cp .env.example .env
```

| Variable | Obligatoria | Para qué sirve |
|---|---|---|
| `DB_HOST`, `DB_PORT` | No | Dónde escucha MariaDB. Por defecto `localhost` y `3306`. Dentro de Docker el bot usa `db:3306`, que fija el `docker-compose.yml`. |
| `DB_NAME`, `DB_USER` | No | Base de datos y usuario de la aplicación. Por defecto `noghost` y `noghost`. |
| `DB_PASSWORD` | **Sí** | Contraseña del usuario de la aplicación. La elige cada uno. |
| `MARIADB_ROOT_PASSWORD` | **Sí** | Contraseña del administrador de MariaDB. La elige cada uno. |
| `TELEGRAM_BOT_TOKEN` | Solo para el bot | Token del bot de Telegram. Cada uno crea el suyo con [@BotFather](https://t.me/BotFather) y no lo comparte. |
| `PAYMENT_MODE` | No | `off` (por defecto: sin pasarela, todo se cobra en el local), `mock` (pasarela simulada) o `real` (Stripe Sandbox). |
| `SMTP_HOST`, `SMTP_PORT` | No | Servidor de correo. En Docker el bot usa `mail:1025` (Mailpit); desde el equipo, `localhost:1025`. |

Las contraseñas se fijan la **primera vez** que arranca la base de datos; si las cambias después, mira «Problemas frecuentes».

**El `.env` nunca se sube a Git** (el repositorio es público). Si un token o una contraseña acaba en un commit, se da por filtrado: revoca el token en el momento (en BotFather, `/revoke`) y cambia la contraseña. Borrar el commit no basta.

## Ejecución

1. Levanta la base de datos y el correo de pruebas:

   ```bash
   docker compose up -d db mail
   ```

2. Espera a que `db` esté `healthy` (unos 20 segundos la primera vez):

   ```bash
   docker compose ps
   ```

3. La bandeja de Mailpit está en <http://localhost:8025>.

4. Compila e instala los módulos (una vez, y cada vez que cambie `core`) y arranca la aplicación de escritorio:

   ```bash
   mvn install
   mvn -pl app javafx:run
   ```

   Desde VS Code, ejecuta la clase `es.unileon.noghost.app.Lanzador` (botón *Run* encima de su `main`).

5. Opcional, el bot de Telegram (necesita `TELEGRAM_BOT_TOKEN` en el `.env`):

   ```bash
   docker compose up -d --build bot
   docker compose logs -f bot
   ```

Si la base de datos no responde, la aplicación no se cierra: avisa y ofrece reintentar. El detalle técnico se guarda en `logs/noghost-app.0.log`.

## Tests

```bash
mvn test
```

No necesitan la base de datos en marcha.

## Datos de prueba

`db/init/90-datos-prueba.sql` carga 4 servicios: 3 activos (Corte de pelo, Tinte completo y Manicura) y 1 inactivo (Depilación de cejas), que el catálogo muestra como «Inactivo» y no se ofrece para reservar. Los usuarios de prueba de los tres roles llegarán con RF-01 (inicio de sesión).

## Operaciones habituales

| Qué | Comando |
|---|---|
| Parar los contenedores (sin perder datos) | `docker compose stop` |
| Volver a arrancarlos | `docker compose start` |
| Ver los logs | `docker compose logs -f db` (o `mail`, `bot`) |
| Recrear la base de datos desde cero con los scripts de `db/init/` (**borra todos los datos**) | `docker compose down -v` y después `docker compose up -d db mail` |

## Problemas frecuentes

| Síntoma | Causa y solución |
|---|---|
| La app avisa «Base de datos no disponible» | `db` no está en marcha o aún no está `healthy`: `docker compose up -d db`, espera a `healthy` en `docker compose ps` y pulsa Reintentar. |
| `Access denied for user 'noghost'` después de cambiar la contraseña en el `.env` | MariaDB solo lee las contraseñas la primera vez, con el volumen vacío. Vuelve a poner la anterior o recrea la base de datos con `docker compose down -v` (borra los datos). |
| `required variable DB_PASSWORD is missing a value: Falta DB_PASSWORD en el .env` | No hay `.env` o le faltan las contraseñas: `cp .env.example .env` y rellena `DB_PASSWORD` y `MARIADB_ROOT_PASSWORD`. |
| `port is already allocated` o `address already in use` en el 3306 | Ya hay otro MySQL o MariaDB en el equipo. Pon otro puerto en el `.env`, por ejemplo `DB_PORT=3307`; la app y Docker lo leen los dos. |
| `permission denied while trying to connect to the Docker daemon socket` | Tu usuario no está en el grupo `docker`: `sudo usermod -aG docker $USER` y cierra la sesión. |
| Maven falla con «NoGhost necesita un JDK 21 o superior», o `mvn -v` no dice Java 21 | Instala `openjdk-21-jdk` y elígelo con `sudo update-alternatives --config java` y `sudo update-alternatives --config javac` (o exporta `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`). |

## Estructura del repositorio

```
core/      Dominio, controladores y DAO (sin JavaFX)
app/       Aplicación de escritorio JavaFX: vistas FXML y sus controladores
bot/       Bot de Telegram (se ejecuta en Docker)
db/init/   Scripts SQL numerados: esquema y datos de prueba
docs/      ERS, casos de uso, diseño, registro de cumplimiento y fichas de patrones
docker-compose.yml   Base de datos, correo de pruebas y bot
.env.example         Plantilla de configuración (el .env no se sube)
```

## Documentación

Índice de los artefactos de análisis y diseño en [`docs/README.md`](docs/README.md).

## Cómo trabajamos

- `main` está protegida: solo se cambia con una PR revisada por otra persona y se fusiona con merge commit.
- Una rama por tarea, creada desde `main` actualizada (`feat/...`, `fix/...`, `docs/...`).
- Commits pequeños en [Conventional Commits](https://www.conventionalcommits.org/es/) y en español: `tipo(ámbito): qué hace`.
- Cada PR actualiza su fila en `docs/cumplimiento.md`.

## Equipo

| Integrante | Responsabilidades |
|---|---|
| Erik Missere Baumann | Reservas, motor Anti-Ghosting e integración con Telegram |
| Fernando Javier Manzano Pinto | Catálogo de servicios, calendario, paginación e informes |
| Jonatan Yepes Carvalho | Autenticación, seguridad, clientes, roles y auditoría |
