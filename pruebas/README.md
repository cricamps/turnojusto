# Pruebas de TurnoJusto

| Tipo | Dónde | Qué verifica | Cuándo corre |
|---|---|---|---|
| Caja blanca (unitarias y de servicio) | `services/*/src/test` (JUnit 5, Mockito, MockMvc) | Reglas de negocio, permisos por rol en los controladores, algoritmo de equidad, outbox y consumidores de eventos | CI en cada push (`ci.yml`), con cobertura JaCoCo |
| Caja blanca (función) | `services/fn-notificaciones/src/test` | Redacción de cada correo, idempotencia (CP-16), reintentos y redirección en QA | CI y despliegue de la función |
| Caja gris (interfaz) | `frontend/e2e` (Playwright, Pixel 5 · 360 px) | Mis turnos en celular (CP-11) con datos de QA en un arnés, sin Entra ni la API | CI en cada push |
| Caja negra (API en QA) | `pruebas/newman` (colección Postman) | Salud de los 5 microservicios, 401 sin token (CP-01), 403 por rol (CP-13, CP-34) y aislamiento por sucursal (CP-03) | Después de cada despliegue (`regresion-qa.yml`) |
| Caja negra (seguridad) | `pruebas/zap/reglas.tsv` | Escaneo pasivo OWASP ZAP de la SPA y la API | Después de cada despliegue y días hábiles |
| Rendimiento (carga) | `pruebas/jmeter` (JMeter 5.6 con `jmeter-maven-plugin`) | CP-12: 50 usuarios concurrentes sobre la SPA, la salud de los 5 microservicios y el rechazo sin token; con `-Dtoken` también la mezcla autenticada 70/20/10. Criterios: p95 < 800 ms y errores < 1 % | A mano: workflow *Rendimiento QA* (también lee CPU, memoria y latencia de CloudWatch) |
| Rendimiento (carga autenticada) | `pruebas/carga/carga_autenticada.js` | CP-12 con sesión real: 70 % Mis turnos, 20 % calendario, 10 % propuesta; generación del mes medida en serie | A mano, en la consola del navegador con la sesión iniciada |

## Ejecutar la prueba de carga (CP-12)

```bash
# Desde GitHub: Actions → Rendimiento QA → Run workflow (usuarios, duración y etiqueta de la medición).
# En local (descarga JMeter de Maven Central; el reporte HTML queda en pruebas/jmeter/target/jmeter/reports/):
mvn -f pruebas/jmeter/pom.xml verify -Dusuarios=50 -Dduracion=600
```

La parte autenticada se ejecuta en el navegador con la sesión iniciada (el token no sale del navegador):
pegar `pruebas/carga/carga_autenticada.js` en la consola y ejecutar `await TJCarga.mezcla({ usuarios: 50, duracionS: 600 })`.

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
