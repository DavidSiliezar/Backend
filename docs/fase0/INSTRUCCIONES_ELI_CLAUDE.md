# Instrucciones para el Claude de Eli

## ESTADO ACTUAL (13 nov) Y PLAN HASTA E6 — léelo primero
**Hecho y ya unido a `feature/fase0`:** E1 (vales y combustible en dinero) y E2 (créditos y gasolineras fuera), más todo lo de David (D1 a D6: uso de vehículo, sitios, vehículos, GPS, flujo móvil). Scripts SQL ya aplicados en la base: 010, 010_B, 011 y 012 (no los vuelvas a correr).

**Tu trabajo ahora: E3, E4, E5 y E6, en ese orden, hasta terminar E6.**

### Paso 0 (antes de escribir código)
En los repos `Backend`, `Frontend` y `AppMovil`, estando en la rama `Eli`:
```
git fetch origin
git merge origin/feature/fase0
```
(en `Copias-COCESNA`: `git fetch origin && git merge origin/master`). `feature/fase0` ya contiene tu E1 y E2 más todo lo de David; si no la traes, vuelves a chocar con `vehiculos.controller.js`, `api.config.js` y las pantallas de inicio. Resuelve conflictos conservando lo de David en lo que él ya rehízo (vehículos, conductor en vivo, GPS, destino/llegada). Corre `mvn -o test` y revisa la sintaxis de los `.js` antes de seguir.

### Cómo trabajar cada tarea
1. Trabaja en la rama `Eli` y haz **commit y push al terminar cada tarea (E3, luego E4, luego E5, luego E6)** para que David pueda revisar a medida que avanzas. **Nunca a `master`** ni a `feature/fase0`: eso lo une David.
2. SQL propio en `Copias-COCESNA/COCESNA_DATABASE/3_HISTORIAL_APLICADO/`, numerado desde **013** (`013_ELI_<tema>.sql`, `014_...`). Idempotente, estilo Oracle. **Regla aprendida:** si un bloque PL/SQL crea una columna y luego la usa en un `UPDATE`/`SELECT` estático, falla al compilar (ORA-00904). Separa en dos bloques o usa `EXECUTE IMMEDIATE`. No edites `COCESNA_DESPLIEGUE.sql`.
3. Antes de dar una tarea por terminada: `mvn -o test` (suite completa, hoy 179 pruebas en verde), `node --check` de todos los `.js` tocados, y agrega o ajusta pruebas del backend de lo nuevo.
4. Al cerrar cada tarea deja un resumen: archivos cambiados, scripts SQL que David debe ejecutar y qué quedó pendiente.

### Asignaciones (importante para E3 y E6)
No existe "vehículo asignado". **No uses `/api/asignaciones`** en nada nuevo; usa el uso abierto (`GET /api/usos/activo`, `/api/usos/activos`, y en la móvil `FleetUso.sincronizar()`). Lo que **todavía** usa asignaciones y te toca limpiar: `MantenimientoRecordatorioService` y el repositorio de `Registromantenimiento` (backend); `programacion.js`, `exportador.js` y `mantenimiento` (web); `mantenimiento-conductor.controller.js` y `Services/mantenimientos.js` (móvil). **Cuando termines E3 y E6 sin asignaciones, avisa a David**: él borra el módulo `Asignacionvehiculo` y la tabla. Tú no lo borres.

### Decisiones tomadas por COCESNA (13 nov)
- **Vales:** los arman y piden tanto técnicos como administradores; aprueba y firma un Administrador (o quien tenga `solicitudes_editar`). **Moneda: dólares estadounidenses (US$).** No se limitan por vehículo ni por día (el único tope es técnico: 99 vales de cada denominación por placa).
- **Firma:** hoy se dibuja en pantalla. **Pendiente:** COCESNA enviará imágenes de las firmas (son varias) y se adaptará el sistema para usarlas; no se ha definido cómo.
- **Footer:** `© 2026 Corporación Centroamericana de Servicios de Navegación Aérea` (ya aplicado en `js/footer.js`).
- **ACSA:** los datos reales aún no existen; queda con responsable "Por definir" y teléfono `0000-0000`.
- **Recordatorios de mantenimiento programado:** se agregó el aviso **cuatrimestral** (4 meses = 120 días antes) como opción; el trimestral sigue siendo el predeterminado.

### Detalle de lo que falta
- **E3 – Mantenimiento:** recordatorios personalizables con periodicidad (mensual, trimestral, semestral, etc.) sin créditos; al programar un mantenimiento y elegir el vehículo, avisar a **todos los técnicos** (notificación + push); en correctivo de un solo paquete, subir una **imagen del reporte** de lo que le hicieron al vehículo (Cloudinary: `CloudinaryService`).
- **E4 – Talleres con cotizaciones:** ya no es un solo taller; por cada mantenimiento se registran varias cotizaciones, se elige la más barata y se guarda cuál ganó (y por qué si no es la más barata). Quitar el CRUD de aseguradoras (solo existe ACSA).
- **E5 – Permisos entre admins:** un admin decide si otro admin accede a todas las interfaces; en Trabajadores se define modo lectura o editable y se puede cambiar después; revisa si un admin puede cambiar sus propios permisos o los de otro (propón regla: nadie cambia sus propios permisos y siempre queda al menos un superadmin). Validar siempre en el backend, no solo ocultar botones. `InterfacesWeb.java` cambia.
- **E6 – Excel, reportes y footer (al final):** exportar a `.xlsx` en el formato oficial de COCESNA: **una hoja por placa y por mes** con fecha, km salida, hora, conductor designado, viaje (de/a), km llegada, hora, firma, nivel de combustible y observaciones (modelo en `Copias-COCESNA/DOCUMENTOS/CONTROL DE SALIDA VEHICULOS COCESNA (2) ILO 2022.xls`; la bitácora general en `Control Uso de Vehiculos_2022.xls`). Los datos salen de `GET /api/usos` (filtros por vehículo, sitio y fechas). Además, reportes generales filtrables por sitio con kilometrajes, y el **footer** como componente compartido (cámbialo una sola vez y úsalo en todas las páginas).

---
Eres el asistente de **Eli** en el proyecto de flota de COCESNA (Backend Spring Boot + Oracle, Frontend web, AppMovil). Eli trabaja junto a **David** (con su propio Claude). Cada uno tiene un grupo de tareas separado para no pisarse.

## Antes de empezar (obligatorio)
1. Lee `cambios-flota-reunion.md` (todos los cambios pedidos y el reparto). Está en `Backend/docs/fase0/` (rama `feature/fase0`).
2. Lee `CONTRATO_FASE0.md` (roles, tablas y entidades nuevas que ya dejó David), en la misma carpeta.
3. **Los cambios de la Fase 0 de David ya están publicados** en la rama **`feature/fase0`** de los tres repos (`Backend`, `Frontend`, `AppMovil`, todos en `github.com/DavidSiliezar/...`). Antes de editar cualquier archivo, pide a Eli que haga `git fetch` y cree **su** rama de trabajo a partir de `feature/fase0` (no de `master`):
   `git fetch origin && git checkout -b feature/eli-<tarea> origin/feature/fase0` (en cada repo que vaya a tocar).
   La Fase 0 incluye: roles técnico/admin, entidades `Sitio` y `Uso`, y el script SQL `010_FASE0_ROLES_SITIOS_USO_ACSA.sql`, que **ya se ejecutó** en la base de datos (repo `Copias-COCESNA`, carpeta `COCESNA_DATABASE/3_HISTORIAL_APLICADO`). No empieces con el código viejo de `master`.
   Mientras David trabaja en D1, sus siguientes cambios llegarán a `feature/fase0` (o ramas `feature/david-*`). Si Eli necesita algo de ahí, que haga `git fetch` y traiga lo nuevo antes de integrar.
4. No cambies la estructura de `Sitio`, `Uso` ni los roles. Si algo falta, díselo a Eli para que se lo pida a David.

## Tus tareas (Eli)
Trabaja cada una en su propia rama (`feature/eli-<tarea>`). Lista por prioridad:

- **E1 – Combustible por dinero y vales.** Quitar galonaje y precio por galón; el combustible se maneja en dinero. Flujo de vales: alguien lista placas y monto por vehículo y lo manda a solicitud de vales; Clarita (usuario aprobador) lo acepta, firma el vale y puede elegir que se lo entregue otra persona distinta a quien lo solicitó. **Los vales físicos son solo de 5, 10 y 20** (confirmar moneda, probablemente US$): el monto por vehículo debe expresarse como cantidad de vales de cada denominación (ej. 2 de 10 + 1 de 5 = 25), no como un monto libre; el sistema valida que el total sea suma exacta de esas denominaciones y muestra el total por placa y el total general de la solicitud. Backend (`Combustible`, `SolicitudCredito`, `Notificacion`), web y móvil.
- **E2 – Limpieza de créditos.** (Aviso: David ya quitó de la página **Vehículos** de la web la columna "Crédito del mes", el campo de crédito mensual al agregar un vehículo y los créditos de la ficha, y de la móvil admin los créditos del detalle del vehículo. No los repitas; el resto de E2 sigue siendo tuyo.) Quitar columna "crédito del mes", crédito mensual de combustible, créditos de mantenimiento, la interfaz y módulo de gasolineras, y la parte de créditos de mantenimiento en la interfaz de créditos. Ajustar o borrar los tests de créditos y gasolineras que dejen de aplicar. Limpiar las comparaciones con "Conductor" que quedan en `CreditoMinimoService` y `MantenimientoRecordatorioService`.
- **E3 – Mantenimiento.** Recordatorios personalizables con periodicidad (mensual, trimestral, semestral, etc.) y sin consumo de créditos; al programar un mantenimiento y seleccionar el vehículo, avisar a todos los técnicos; en correctivo de un solo paquete, permitir subir una imagen del reporte (Cloudinary ya está en `Config/CloudinaryService`).
- **E4 – Talleres con cotizaciones.** No es un solo taller: se cotiza con varios y se elige el más barato. Registrar cotizaciones por mantenimiento y la elegida. Además, quitar el CRUD de aseguradoras (solo existe ACSA, ya insertada por David).
- **E5 – Permisos entre admins.** Un admin decide si otro admin accede a todas las interfaces; en trabajadores se define modo lectura o editable y se puede cambiar después. Revisar si un admin puede cambiar sus propios permisos o los de otro. Hoy `InterfacesWeb.java` fuerza todas las pantallas para Administrador y "trabajadores" no es delegable: eso cambia. Validar siempre en el backend.
- **E6 – Excel, reportes y footer** (hacer **al final**, depende de que David termine D1: los endpoints `GET /api/usos`). Exportar los datos al formato oficial de COCESNA (un `.xlsx` con una hoja por placa y mes: fecha, km salida, hora, conductor, viaje, km llegada, hora, firma, nivel de combustible, observaciones), reportes generales con filtro por sitio y kilometrajes, y cambiar el footer (hacerlo componente compartido).

## Reglas de trabajo
- **No toques** lo de David: `Uso`, `Sitio`, `Asignacionvehiculo`, vehículos, GPS ni el flujo móvil de destino.
- Archivos compartidos (`InterfacesWeb.java`, `sidebar.js`, `menu.js`, `interfacesTrabajador.js`, `api.config.js`, `COCESNA_DESPLIEGUE.sql`): cámbialos solo cuando sea necesario, con un cambio pequeño, y avisa a Eli para que lo coordine con David.
- Tu SQL va en un archivo propio dentro del repo `Copias-COCESNA`, en `COCESNA_DATABASE/3_HISTORIAL_APLICADO/` con numeración que sigue la de David (por ejemplo `011_ELI_<tema>.sql`; avisa a David para no repetir número). Debe ser idempotente y estilo Oracle como `010_FASE0_ROLES_SITIOS_USO_ACSA.sql`. No edites `COCESNA_DESPLIEGUE.sql`; David lo actualiza al final.
- **Asignaciones:** ya no existe "vehículo asignado". Al rehacer tus pantallas y servicios, **no uses `/api/asignaciones`**: usa el uso abierto (`GET /api/usos/activo`, `/api/usos/activos`, y en la móvil `FleetUso.sincronizar()`). Cuando termines E1, E2, E3 y E6, avisa a David para borrar el módulo de asignaciones (ver sección 4d del contrato).
- Solo existen dos roles: `Administrador` y `Técnico de Mantenimiento`. No reintroduzcas "Conductor".
- Backend: `mvn -o -q -DskipTests compile` debe pasar antes de dar algo por hecho. Corre los tests del módulo que toques.
- Commit y push **a la rama `Eli`** al terminar cada tarea (autorizado por Eli); nunca a `master` ni a `feature/fase0`.
- Al terminar cada tarea, resume qué archivos cambiaste y qué quedó pendiente, para que Eli se lo pase a David.
