# Fichas de patrones de diseño

Una ficha de una página por patrón GoF que usa NoGhost, en `docs/patrones/<patron>.md`. La escribe quien crea el patrón, en la misma PR que el código, y se enlaza desde la tabla «Patrones de diseño» de [`cumplimiento.md`](../cumplimiento.md). Las fichas son material directo para el informe final y para la defensa.

## Nombres de los ficheros

En minúsculas, sin tildes y con guiones:

| Patrón | Fichero |
|---|---|
| MVC | `mvc.md` |
| DAO | `dao.md` |
| Singleton | `singleton.md` |
| Builder | `builder.md` |
| Chain of Responsibility | `chain-of-responsibility.md` |
| State | `state.md` |
| Adapter (Telegram, Stripe y SMTP) | `adapter-telegram.md`, `adapter-stripe.md`, `adapter-smtp.md` |
| Observer | `observer.md` |
| Decorator | `decorator.md` |
| Proxy | `proxy.md` |
| Fachada | `fachada.md` |
| Método factoría | `metodo-factoria.md` |
| Command | `command.md` |
| Template Method | `template-method.md` |
| Strategy | `strategy.md` |
| Iterator | `iterator.md` |
| Prototype | `prototype.md` |
| Bridge | `bridge.md` |
| Memento | `memento.md` |

## Plantilla

Copia este bloque en la ficha nueva y rellena cada apartado.

```markdown
# <Patrón>

- **Autor:** <nombre>
- **RF:** RF-NN (y CU-NN)
- **PR:** #NN

## Problema en NoGhost

Qué problema concreto de NoGhost resuelve, en dos o tres frases.

## Clases

| Clase | Papel en el patrón |
|---|---|
| `NombreClase` | Rol del patrón (por ejemplo, contexto, estado concreto, fachada) |

## En el diseño

- **Diagrama de clases de diseño:** figura y página de `DiagramasClases_NoGhost.pdf`.
- **Diagrama de colaboración:** figura y página de `DiagramasColaboracion_NoGhost.pdf`.
- Cambios respecto al diseño, si los hay (anotados también en `cumplimiento.md`).

## Test que lo demuestra

`ruta/del/Test.java`, método `nombreDescriptivoDelTest`: qué comprueba y por qué demuestra el patrón.

## Sin el patrón

Cómo quedaría el código sin él (por ejemplo, un `switch` repartido en varias clases) y qué habría que tocar al añadir otra variante.
```
