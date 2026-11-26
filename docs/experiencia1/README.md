# Documentos de la Experiencia 1 actualizados (versión 4 · semana 6)

Estos son los documentos entregados en las semanas 1 a 3, actualizados con lo que aprendimos al construir y desplegar los Sprints 1 y 2. Cada documento mantiene su contenido original y agrega una sección al final con los cambios y su motivo.

| Documento | Qué se actualizó |
|---|---|
| [Propuesta y plan de trabajo](TSY2201_EXP1_Propuesta_y_plan_de_trabajo_TurnoJusto_v4.docx) | Fecha y versión. Nueva **Parte IV**: 10 cambios de arquitectura y tecnología (qué decía, cómo quedó y por qué: hosting de la SPA, ALB interno en vez de Cloud Map, inquilino de Entra ID, TLS sin billetera, resiliencia, outbox, feriados por migración, etc.), precisiones al criterio de equidad del algoritmo y el seguimiento de las actividades 15 a 23 del plan de trabajo. |
| [Plan de pruebas](TSY2201_EXP1_Plan_de_pruebas_TurnoJusto_v4.docx) | Fecha. Nueva sección **Estado de ejecución al Sprint 2**: estado de los 32 casos con la prueba automatizada que los cubre, y los ajustes al plan (datos de semilla, datos sustitutos para CP-05, Testcontainers, corrección de la numeración de tres pruebas). |
| [Plan de gestión de riesgos](TSY2201_EXP1_Plan_de_gestion_de_riesgos_TurnoJusto_v4.docx) | Nueva sección **Seguimiento de riesgos al Sprint 2**: qué riesgos ocurrieron (R01, R02, R15), la respuesta aplicada y su estado, y dos riesgos nuevos (R16 restricciones de la cuenta académica y R17 datos del piloto). |
| [Plan de gestión de calidad](TSY2201_EXP1_Plan_de_gestion_de_calidad_TurnoJusto_v4.docx) | Se completó el **registro de mediciones** del 01-11 al 29-11 (antes decía «Por medir») y se agregó **Mediciones del Sprint 2**: pruebas y cobertura por microservicio e indicadores de equidad, seguridad y tiempo. |
| [Plan de comunicaciones](TSY2201_EXP1_Plan_de_comunicaciones_TurnoJusto_v4.docx) | Fecha. Nueva sección **Ajustes de la semana 6**: revisión docente en el sistema y en GitHub con una etiqueta por sprint, notas de versión, avisos por correo en el Sprint 3 y manejo de secretos. |

> La tabla de contenido de cada documento se actualiza en Word con *Referencias → Actualizar tabla*.

Documentos técnicos del repositorio que también se actualizaron en esta entrega:

- [`docs/AVANCE_SPRINT2.md`](../AVANCE_SPRINT2.md): funcionalidades del Sprint 2 y estado de la arquitectura.
- [`docs/CAMBIOS_MODELO_DATOS.md`](../CAMBIOS_MODELO_DATOS.md): migraciones v3 del modelo de datos.
- [`README.md`](../../README.md): arquitectura con los 4 microservicios, API y configuración del despliegue.
