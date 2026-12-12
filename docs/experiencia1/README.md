# Documentos de la Experiencia 1 actualizados (versión 7 · semana 8, 11-12-2026)

Estos son los documentos entregados en las semanas 1 a 3, actualizados con lo que aprendimos al construir, desplegar,
probar y optimizar los Sprints 1 a 4. Cada documento mantiene su contenido original y agrega al final una sección por
semana con los cambios y su motivo. Las versiones anteriores quedan en el historial de Git.

| Documento | Versión | Qué se actualizó en la versión 7 (11-12-2026) |
|---|---|---|
| [Plan de pruebas](TSY2201_EXP1_Plan_de_pruebas_TurnoJusto_v7.docx) | v7 | Nueva sección **Ejecución de pruebas QA en el ambiente desplegado**: 9 casos nuevos (CP-35 a CP-43), resumen de los 43 casos (42 aprobados) y un pantallazo por caso con el resultado esperado y el obtenido. |
| [Plan de gestión de calidad](TSY2201_EXP1_Plan_de_gestion_de_calidad_TurnoJusto_v7.docx) | v7 | Mediciones de la campaña QA: casos ejecutados, fallas por gravedad, regresiones, tiempos por pantalla y con 50 usuarios. |
| [Plan de gestión de riesgos](TSY2201_EXP1_Plan_de_gestion_de_riesgos_TurnoJusto_v7.docx) | v7 | Seguimiento al 11-12: R18 (presupuesto del Learner Lab) materializado y nuevos R23 a R25. |
| [Propuesta y plan de trabajo](TSY2201_EXP1_Propuesta_y_plan_de_trabajo_TurnoJusto_v7.docx) | v7 | **Parte VII**: seguimiento de las actividades 30 a 32 (pruebas QA, correcciones v0.5.1 y video funcional). |
| [Plan de comunicaciones](TSY2201_EXP1_Plan_de_comunicaciones_TurnoJusto_v6.docx) | v6 (sin cambios) | No cambiaron los interesados ni los canales. |

**Versión 6 (09-12-2026):**

| Documento | Qué se actualizó en la versión 6 |
|---|---|
| Propuesta y plan de trabajo | Nueva **Parte VI**: cambios de la semana 8 respecto de la propuesta (límites del API Gateway, secuencias e inserción por lotes en ASG, cachés de lectura, SPA dividida con CSP completa, recuperación de QA) y seguimiento de las actividades 26 a 31 del plan de trabajo. |
| Plan de pruebas | Nueva sección **Estado de ejecución y trazabilidad al Sprint 4**: los 34 casos con su evidencia y estado (21 Aprobados, 13 Parciales, 0 Pendientes), resultados de las pruebas de rendimiento de CP-12 antes y después de optimizar, y ajustes al plan (carga con sesión desde el navegador, registro de defectos). |
| Plan de gestión de riesgos | Seguimiento al Sprint 4: R05 (latencia entre nubes) y R18 (Learner Lab) ocurrieron y se mitigaron; riesgos nuevos R21 (límites por defecto de servicios administrados) y R22 (hosting de la SPA). |
| Plan de gestión de calidad | Mediciones del Sprint 4: pruebas y cobertura por componente e indicadores de calidad, incluidos tiempo de respuesta, errores, consumo de recursos y defectos cerrados. |
| [Plan de comunicaciones](TSY2201_EXP1_Plan_de_comunicaciones_TurnoJusto_v6.docx) | Ajustes de la semana 8: registro de defectos, informe de rendimiento, *pull requests* y resúmenes de despliegue como canales para comunicar la calidad. |

> La tabla de contenido de cada documento se actualiza en Word con *Referencias → Actualizar tabla*.

Documentos técnicos del repositorio que también se actualizaron en esta entrega:

- [`docs/AVANCE_SPRINT4.md`](../AVANCE_SPRINT4.md): pruebas, fallas, correcciones, optimización y estado de la arquitectura en la semana 8.
- [`docs/RENDIMIENTO_S8.md`](../RENDIMIENTO_S8.md): pruebas de rendimiento y optimización (antes y después).
- [`docs/REGISTRO_DEFECTOS.md`](../REGISTRO_DEFECTOS.md): 22 defectos con gravedad, impacto, prioridad, corrección y regresión.
- [`docs/TRAZABILIDAD_PRUEBAS.md`](../TRAZABILIDAD_PRUEBAS.md): matriz entre los casos del plan de pruebas y su evidencia.
- [`docs/gestion`](../gestion/README.md): informe de pruebas y optimización (09-12) e informe de pruebas QA, fallas y rendimiento (11-12) de la semana 8.
- [`README.md`](../../README.md) y [`CHANGELOG.md`](../../CHANGELOG.md).
