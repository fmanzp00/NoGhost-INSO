# Documentación de NoGhost

Artefactos de análisis y diseño del proyecto (versión 1.1) y registros que se mantienen durante la implementación.

## Índice

| Documento | Qué contiene |
|---|---|
| [`ERS_NoGhost_v1.1.pdf`](ERS_NoGhost_v1.1.pdf) | Especificación de Requisitos de Software (IEEE 830), revisión 1.1: los 49 requisitos funcionales, los no funcionales y las interfaces externas. |
| [`CasosDeUso_NoGhost_completo.pdf`](CasosDeUso_NoGhost_completo.pdf) | Modelo de casos de uso: los casos de uso CU-01 a CU-49 en formato completo, uno por RF. |
| [`ModeloDominio_NoGhost.pdf`](ModeloDominio_NoGhost.pdf) | Modelo del dominio: clases conceptuales, atributos, asociaciones y contratos de las operaciones. |
| [`DiagramasClases_NoGhost.pdf`](DiagramasClases_NoGhost.pdf) | Diagramas de clases de diseño (DCD): diagrama general, un diagrama por paquete y una vista por patrón de diseño. |
| [`DiagramaGeneral_NoGhost.pdf`](DiagramaGeneral_NoGhost.pdf) | El diagrama de clases de diseño completo en una sola página: todas las clases con sus atributos, operaciones y relaciones. |
| [`DiagramasColaboracion_NoGhost.pdf`](DiagramasColaboracion_NoGhost.pdf) | Diagramas de colaboración: cómo realizan los objetos cada operación del sistema y dónde actúa cada patrón. |
| [`INSO_G20.pdf`](INSO_G20.pdf) | Propuesta inicial de la práctica. |
| [`cumplimiento.md`](cumplimiento.md) | Registro de cumplimiento: estado de cada RF en `main`, requisitos nuevos, cambios respecto a los artefactos, Issues del profesor y patrones. Base del informe final. |
| [`patrones/`](patrones/README.md) | Una ficha por patrón de diseño: problema en NoGhost, clases, figura del diseño, test que lo demuestra y qué pasaría sin él. |

## Regla

Los PDF son la versión 1.1 de los artefactos y **no se editan**. Si el código se aparta de un PDF (un nombre de clase, una firma, un paso de un caso de uso), el cambio se anota en [`cumplimiento.md`](cumplimiento.md), en la fila del RF y en «Cambios respecto a los artefactos», en la misma PR que lo introduce.
