# Registro de cumplimiento

Estado de cada requisito funcional de la ERS 1.1 (`ERS_NoGhost_v1.1.pdf`) en el código de `main`. Es la base del informe final de cumplimiento.

## Regla

- **Cada PR actualiza su fila:** estado, PR, clases principales, tests y cambios respecto al diseño. Una PR que no toca este fichero no está terminada.
- Si el código se aparta de un artefacto de `docs/` (ERS, casos de uso, modelo del dominio, diagramas de clases o de colaboración), el cambio se anota aquí, en su fila y en «Cambios respecto a los artefactos». Los PDF no se editan.
- Los nombres de los RF son los de la ERS 1.1.

## Estados

| Estado | Significado |
|---|---|
| Pendiente | Está en el plan y aún no hay código en `main`. |
| En curso | Hay una rama o una PR abierta. |
| Implementado | Fusionado en `main` tal como lo describen los artefactos. |
| Modificado | Fusionado en `main` con cambios respecto a los artefactos (se explican en Notas). |
| Fuera del plan | No se implementa en esta entrega; va al informe como no implementado. |

## Requisitos funcionales

Nivel 1: mínimo obligatorio. Nivel 2: si llevamos el ritmo. Nivel 3: solo con todo el nivel 1 en `main`.

| RF | Requisito | Nivel | Responsable | Estado | PR | Clases principales | Tests | Notas y cambios respecto al diseño |
|---|---|---|---|---|---|---|---|---|
| RF-01 | Inicio de Sesión (Login) | 1 | Jonatan | Pendiente | | | | |
| RF-02 | Aplicación de penalización por inasistencia (Anti-Ghosting) | 1 | Erik | Pendiente | | | | |
| RF-03 | Envío de Recordatorios | 1 | Fernando | Pendiente | | | | |
| RF-04 | Cancelación de Reserva | 1 | Erik | Pendiente | | | | |
| RF-05 | Registro inicial de método de pago (Módulo Opcional) | 3 | Erik | Pendiente | | | | Con Stripe Sandbox. |
| RF-06 | Registro de usuario (vía App y Telegram) | 1 | Jonatan | Pendiente | | | | |
| RF-07 | Reserva de cita vía Telegram | 1 | Erik | Pendiente | | | | |
| RF-08 | Gestión del Catálogo de Servicios | 1 | Fernando | Pendiente | | | | |
| RF-09 | Paginación y Filtrado de Citas y Clientes | 2 | Fernando | Pendiente | | | | |
| RF-10 | Consulta de Historial y Deuda del Cliente | 2 | Jonatan | Pendiente | | | | |
| RF-11 | Gestión de Usuarios y Roles | 1 | Jonatan | Pendiente | | | | |
| RF-12 | Configuración de Parámetros Anti-Ghosting | 2 | Jonatan | Pendiente | | | | |
| RF-13 | Generación de Reportes Financieros y Absentismo | 3 | Fernando | Pendiente | | | | |
| RF-14 | Registro de Cobro Manual en Efectivo | 1 | Fernando | Pendiente | | | | |
| RF-15 | Sincronización de Estado de Citas en Tiempo Real | 1 | Fernando | Pendiente | | | | |
| RF-16 | Gestión de Horarios y Disponibilidad de Empleados | 1 | Erik | Pendiente | | | | Dentro de RF-43 (`ValidadorTurno`). |
| RF-17 | Auditoría y Registro de Actividad de Usuarios | 1 | Jonatan | Pendiente | | | | |
| RF-18 | Vinculación de Cuenta de Telegram mediante Inicio de Sesión | 1 | Erik | Pendiente | | | | |
| RF-19 | Copia de Seguridad y Restauración de Base de Datos | 2 | Fernando | Pendiente | | | | |
| RF-20 | Gestión de Lista Negra de Clientes | 2 | Erik | Pendiente | | | | |
| RF-21 | Gestión de Promociones y Descuentos | 3 | Jonatan | Pendiente | | | | |
| RF-22 | Notificación de Cambios en Citas por Parte del Local | 1 | Jonatan | Pendiente | | | | |
| RF-23 | Valoración y Feedback del Servicio | — | — | Fuera del plan | | | | |
| RF-24 | Gestión de Lista de Espera de Citas | — | — | Fuera del plan | | | | |
| RF-25 | Exportación de Comprobantes de Reserva | — | — | Fuera del plan | | | | |
| RF-26 | Aviso de Huecos Liberados y Adelanto de Citas | — | — | Fuera del plan | | | | |
| RF-27 | Asignación Automática de Empleado Preferido | — | — | Fuera del plan | | | | |
| RF-28 | Gestión de Citas Recurrentes | 3 | Erik | Pendiente | | | | |
| RF-29 | Control de Aforo y Simultaneidad de Servicios | 1 | Erik | Pendiente | | | | Dentro de RF-43 (`ValidadorAforo`). |
| RF-30 | Análisis Estadístico de Rendimiento de Empleados | — | — | Fuera del plan | | | | |
| RF-31 | Notificación de Recordatorio Personalizado | — | — | Fuera del plan | | | | |
| RF-32 | Gestión de Cancelaciones por Causa Mayor | 1 | Erik | Pendiente | | | | |
| RF-33 | Visualización de Calendario Semanal y Mensual | 1 | Fernando | Pendiente | | | | |
| RF-34 | Reagendamiento Rápido por Arrastre (Drag and Drop) | 3 | Fernando | Pendiente | | | | |
| RF-35 | Modificación de Cita por el Cliente | 2 | Erik | Pendiente | | | | |
| RF-36 | Sincronización con Calendarios Externos (Google Calendar / iCal) | — | — | Fuera del plan | | | | |
| RF-37 | Gestión de Fichas Técnicas e Historial de Tratamientos | — | — | Fuera del plan | | | | |
| RF-38 | Configuración de Modo Oscuro / Claro en la App | — | — | Fuera del plan | | | | |
| RF-39 | Gestión de Cierre de Caja Diario | 1 | Fernando | Pendiente | | | | |
| RF-40 | Control de Sesiones Simultáneas y Tiempos de Inactividad | 3 | Jonatan | Pendiente | | | | |
| RF-41 | Notificación de Términos de Protección de Datos (RGPD) | 1 | Jonatan | Pendiente | | | | |
| RF-42 | Reserva Presencial o Telefónica con Alerta de Absentismo | 1 | Jonatan | Pendiente | | | | |
| RF-43 | Reserva de Cita desde la Aplicación de Escritorio | 1 | Erik | Pendiente | | | | Incluye RF-16 y RF-29. |
| RF-44 | Cierre de Sesión | 1 | Jonatan | Pendiente | | | | |
| RF-45 | Recuperación de Contraseña | 3 | Jonatan | Pendiente | | | | |
| RF-46 | Gestión del Perfil y Baja de Cuenta | — | — | Fuera del plan | | | | |
| RF-47 | Consulta del Registro de Auditoría | 2 | Jonatan | Pendiente | | | | |
| RF-48 | Baja Voluntaria de la Lista de Espera | — | — | Fuera del plan | | | | |
| RF-49 | Devolución de Penalizaciones ya Cobradas | — | — | Fuera del plan | | | | |

Resumen: 22 RF de nivel 1, 7 de nivel 2, 7 de nivel 3 y 13 fuera del plan.

## Requisitos nuevos

RF que no están en la ERS 1.1 y se añaden durante la implementación.

| RF | Requisito | Motivo | Responsable | PR |
|---|---|---|---|---|

## Cambios respecto a los artefactos

Diferencias entre el código y los PDF de `docs/`, para el apartado de cambios del informe final.

| Fecha | Artefacto | Qué cambia | Por qué | PR |
|---|---|---|---|---|

## Issues de la revisión del profesor

Cada Issue se arregla en una rama `fix/issue-NN-slug` con una PR que la cierra (`Closes #NN`).

| Issue | Resumen | Responsable | PR | Cambio |
|---|---|---|---|---|

## Patrones de diseño

Cada patrón tiene su ficha en [`patrones/`](patrones/README.md), escrita por quien lo crea en la misma PR, y al menos un test con el nombre del patrón.

| Patrón | RF | Clases | Autor | Nivel | Test | Ficha |
|---|---|---|---|---|---|---|
| MVC | Toda la aplicación (RNF-10) | `core` (modelo y control), `app` (vistas FXML y sus controladores), `bot` | Erik, Jonatan y Fernando | 1 | | |
| DAO | Toda la persistencia (RNF-10) | `DAOBase` y las clases `*DAO` | Jonatan | 1 | | |
| Singleton | Transversal; RF-01 (`SesionUsuario`) | `GestorConexiones`, `ConfiguracionSistema`, `SesionUsuario`, `ServicioAuditoria` | Jonatan | 1 | | |
| Builder | RF-43 | `ReservaBuilder` | Erik | 1 | | |
| Chain of Responsibility | RF-43 (RF-16, RF-29) | `ValidadorReserva`, `ValidadorTurno`, `ValidadorAforo` | Erik | 1 | | |
| State | RF-04, RF-02 | `EstadoCita` y sus cinco estados | Erik | 1 | | |
| Adapter (Telegram) | RF-07, RF-18 | `CanalTelegram` | Erik | 1 | | |
| Observer | RF-17 (y RF-15) | `PublicadorEventos`, `ObservadorCita` | Jonatan | 1 | | |
| Decorator | RF-22 | `NotificadorPanel`, `DecoradorTelegram` | Jonatan | 1 | | |
| Proxy | RF-11 | `ProxyAdministracion` | Jonatan | 1 | | |
| Fachada | RF-14 | `ServicioCobros` | Fernando | 1 | | |
| Método factoría | RF-14 (RNF-08) | `FabricaPasarelas`, `PasarelaPago`, `PagoDesactivado`, `PagoSimulado` | Fernando | 1 | | |
| Command | RF-14, RF-04, RF-02 (botones de la agenda) | `Comando` | Fernando | 1 | | |
| Template Method | RF-03 | `TareaProgramada<T>`, `TareaRecordatorios` | Fernando | 1 | | |
| Strategy | RF-12 | `CalculoImporte` | Jonatan | 2 | | |
| Iterator | RF-09 | `Paginador<T>` | Fernando | 2 | | |
| Prototype | RF-28 | `Cita.clonar()`, `SerieRecurrente` | Erik | 3 | | |
| Adapter (Stripe) | RF-05 | Pasarela de Stripe Sandbox tras `PasarelaPago` | Erik | 3 | | |
| Adapter (SMTP) | RF-45 | `CorreoSMTP` | Jonatan | 3 | | |
| Bridge | RF-13 | `Reporte`, `FormatoExportacion` | Fernando | 3 | | |
| Memento | RF-34 | `MementoCita` | Fernando | 3 | | |
