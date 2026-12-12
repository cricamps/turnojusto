# Guion del video funcional · Semana 8

**Objetivo (indicación del docente):** mostrar el sistema terminado y funcionando **en la nube**
(https://turnojusto.xkcx.cl, nunca en localhost), pantalla por pantalla, como si se lo presentáramos a quienes lo
van a usar. El video cubre el **100 % de las funcionalidades (F1 a F11)** y se organiza por rol. No incluye pruebas,
código ni arquitectura: eso va en los documentos (pruebas) y en el video técnico de la semana 9.

**Duración sugerida:** 12 a 15 minutos. **Grabación:** pantalla completa del navegador con voz; Cynthia narra la parte del
Administrador y Cristobal la del Coordinador y del Empleado (o como lo acuerden).

## Antes de grabar (5 minutos)

1. QA encendido: en GitHub, *Actions → Pausar o reanudar QA → reanudar*, y esperar a que el resumen muestre 5 de 5 servicios sanos.
   El Learner Lab de AWS tiene que estar iniciado.
2. Navegador con zoom al 100 %, sin otras pestañas visibles y con las notificaciones del sistema silenciadas.
3. Tener a mano las tres cuentas demo, una por tipo de usuario: **admin.demo** (Andrea Muñoz Rivas, Administradora), **coordinador.demo** (Carlos Soto Fuentes, Coordinador de Casa Matriz) y **empleado.demo** (Valentina Rojas Díaz, Empleada de Cajas), todas `@CloudeGrupo2.onmicrosoft.com`. Si falla una contraseña, el administrador del inquilino la restablece en Entra.
4. Opcional (login con un usuario que no existe): ingresar con una cuenta sin ficha en TurnoJusto muestra «No tienes acceso todavía».
   Conviene abrir cada una en una ventana de incógnito distinta, así no hay que cerrar sesión entre escenas.
4. Datos de la demo: empresa con sucursales Casa Matriz y otra sucursal, equipo **Cajas** (Casa Matriz) con 5 personas,
   mes de trabajo **enero 2027** (vacío, para generar en vivo) y **diciembre 2026** (ya publicado, para Mis turnos y reportes).

## Escena 1 · Presentación (30 s)

> «TurnoJusto organiza los turnos rotativos de empresas con sucursales y los reparte de forma equitativa según la
> disponibilidad de cada persona. Tiene tres tipos de usuario: Administrador, Coordinador y Empleado. Vamos a recorrer
> lo que puede hacer cada uno.»

## Escena 2 · Inicio de sesión (F1) (1 min)

1. Abrir https://turnojusto.xkcx.cl → **Ingresar con mi cuenta** → elegir **admin.demo** (Microsoft Entra ID).
2. Mostrar que el menú lateral cambia según el rol y el nombre y rol arriba a la derecha.
3. Decir: «el acceso es con la cuenta institucional; cada persona solo ve los datos de su empresa, y el Coordinador solo los de su sucursal».

## Escena 3 · Administrador: empresa y sucursales (F2) (1,5 min)

1. **Empresa y sucursales**: mostrar los datos de la empresa y la lista de sucursales.
2. **Crear una sucursal** de ejemplo (nombre, dirección, comuna, región, horario 09:00–18:00) → guardar.
3. Intentar poner la hora de cierre antes de la de apertura y mostrar el mensaje de validación (no se guarda).
4. Editar la sucursal creada y desactivarla.

## Escena 4 · Administrador: equipos y coordinador (F4) (1 min)

1. **Equipos** → **Crear equipo** en Casa Matriz (por ejemplo «Bodega»).
2. **Asignar coordinador** al equipo y mostrar que queda en el historial.
3. Mostrar que no se puede crear otro equipo con el mismo nombre en la misma sucursal.

## Escena 5 · Administrador o Coordinador: empleados (F3) (2 min)

1. **Empleados**: buscar por nombre o RUT y usar los filtros por sucursal, equipo y estado.
2. **Registrar empleado** con RUT, correo, sucursal y equipo → guardar (se le envía la invitación de Entra).
3. Mostrar el mensaje cuando el RUT tiene un dígito verificador inválido.
4. Abrir una ficha: datos, **historial de traslados** y pestaña **Disponibilidad**.
5. **Trasladar** a una persona a otro equipo y mostrar el historial; **desactivar** y **reactivar** con motivo.

## Escena 6 · Coordinador: turnos y feriados (F5 y F6) (1,5 min)

Cambiar a la ventana de **coordinador.demo**.

1. **Configuración de turnos** del equipo Cajas: mostrar los turnos de la semana (día, horario, personas, vigencia).
2. Crear un turno nuevo y mostrar la marca **Fuera de horario** si sale del horario de la sucursal.
3. **Feriados**: feriados nacionales y regionales y registrar un **día especial** (por ejemplo, inventario) en la sucursal.

## Escena 7 · Empleado: disponibilidad (F7) (1 min)

Cambiar a la ventana de **empleado.demo**.

1. **Mi disponibilidad**: registrar un día en que **no puede** y unas **vacaciones**.
2. Mostrar que no se pueden cruzar dos restricciones.

## Escena 8 · Coordinador: generar y publicar el calendario (F8) (2,5 min) — escena principal

Volver a **coordinador.demo**.

1. **Calendario y propuesta** → equipo Cajas, **enero 2027** → **Generar propuesta** (tarda unos 3 segundos).
2. Explicar la **tabla de equidad**: cuota de cada persona, asignados y desviación; los indicadores y las excepciones.
3. Mostrar que la persona que registró «no puede» en la escena 7 **no quedó asignada** ese día.
4. **Cambiar a una persona** de un turno (solo ofrece a quien está disponible) y ver que se recalculan las cuotas.
5. **Publicar** → mostrar la versión y el **historial**. Comentar que se envía un aviso por correo.

## Escena 9 · Empleado: Mis turnos en el celular y reemplazos (F9 y F10) (2 min)

1. En la ventana de **empleado.demo**, abrir las herramientas del navegador en vista de celular (360 px) o grabar desde
   un celular: **Mis turnos** con el próximo turno destacado.
2. En un turno futuro, **Pedir reemplazo** → elegir compañero (solo aparecen los disponibles) → enviar.
3. Volver a **coordinador.demo** → **Reemplazos** → **Aprobar** la solicitud. Mostrar también **Rechazar**, que exige motivo.
4. Volver al Empleado y mostrar que el turno ya figura en Mis turnos de quien lo cubre.
5. Comentar el caso **entre sucursales**: requiere la aprobación de los dos coordinadores.

## Escena 10 · Reportes, Excel y correos (F11) (1,5 min)

1. **Reportes** (Coordinador o Administrador): rango de meses, indicadores, tabla por sucursal y acumulado por persona
   (en rojo si la desviación supera 1).
2. **Exportar a Excel** y abrir el archivo (hojas Resumen, Personas, Sucursales y Por mes).
3. Mostrar el **correo de aviso** recibido al publicar el calendario o aprobar el reemplazo.

## Escena 11 · Cierre (30 s)

> «Con esto recorrimos las 11 funcionalidades de TurnoJusto con los tres roles, en el sistema desplegado en la nube.
> En los documentos de la entrega están las pruebas de QA, las fallas encontradas y cómo las corregimos, y las
> mediciones de rendimiento.»

## Lista de control (marcar al revisar el video)

| Funcionalidad | Escena | ✔ |
|---|---|---|
| F1 Acceso seguro, roles y aislamiento | 2 | |
| F2 Empresa y sucursales | 3 | |
| F3 Empleados (registro, búsqueda, traslado, desactivación) | 5 | |
| F4 Equipos y coordinador | 4 | |
| F5 Configuración de turnos | 6 | |
| F6 Feriados y días especiales | 6 | |
| F7 Disponibilidad | 7 | |
| F8 Generación equitativa, edición y publicación | 8 | |
| F9 Mis turnos en el celular | 9 | |
| F10 Reemplazos con doble aprobación | 9 | |
| F11 Avisos por correo, reportes y Excel | 10 | |
