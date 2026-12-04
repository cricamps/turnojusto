# Pruebas de TurnoJusto

| Tipo | Dónde | Qué verifica | Cuándo corre |
|---|---|---|---|
| Caja blanca (unitarias y de servicio) | `services/*/src/test` (JUnit 5, Mockito, MockMvc) | Reglas de negocio, permisos por rol en los controladores, algoritmo de equidad, outbox y consumidores de eventos | CI en cada push (`ci.yml`), con cobertura JaCoCo |
| Caja blanca (función) | `services/fn-notificaciones/src/test` | Redacción de cada correo, idempotencia (CP-16), reintentos y redirección en QA | CI y despliegue de la función |
| Caja gris (interfaz) | `frontend/e2e` (Playwright, Pixel 5 · 360 px) | Mis turnos en celular (CP-11) con datos de QA en un arnés, sin Entra ni la API | CI en cada push |
| Caja negra (API en QA) | `pruebas/newman` (colección Postman) | Salud de los 5 microservicios, 401 sin token (CP-01), 403 por rol (CP-13, CP-34) y aislamiento por sucursal (CP-03) | Después de cada despliegue (`regresion-qa.yml`) |
| Caja negra (seguridad) | `pruebas/zap/reglas.tsv` | Escaneo pasivo OWASP ZAP de la SPA y la API | Después de cada despliegue y días hábiles |

## Ejecutar la colección Newman a mano

```bash
npm i -g newman
newman run pruebas/newman/TurnoJusto_permisos_QA.postman_collection.json -e pruebas/newman/QA.postman_environment.json \
  --env-var tenant=<id inquilino> --env-var client_id=<id app> --env-var scope=<scope> \
  --env-var usuario_empleado=empleado.demo@... --env-var clave_empleado=<clave>
```

Sin credenciales, las carpetas *Empleado* y *Coordinador* se omiten. Las credenciales de las cuentas demo se guardan
como secretos de GitHub (`QA_CLAVE_EMPLEADO`, `QA_CLAVE_COORDINADOR`) y nunca en el repositorio.

La relación entre cada caso del plan de pruebas y la prueba que lo cubre está en [`docs/TRAZABILIDAD_PRUEBAS.md`](../docs/TRAZABILIDAD_PRUEBAS.md). Cada prueba empieza su nombre con el caso (por ejemplo `CP-29: …`).
