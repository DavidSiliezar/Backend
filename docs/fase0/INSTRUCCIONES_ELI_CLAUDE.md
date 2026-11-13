# Instrucciones para el Claude de Eli

## Para Eli (lo primero que debes hacer, antes de abrir a tu Claude)
- Haz `git fetch` en el repo `Backend` y lee `docs/fase0/INSTRUCCIONES_ELI_CLAUDE.md` en la rama `feature/fase0`.
- Crea tu rama de trabajo desde ahí: `git checkout -b feature/eli-<tarea> origin/feature/fase0`. Haz lo mismo en `Frontend` y `AppMovil` cuando vayas a tocarlos.
- **No corras el script 010** si usas la misma base que David: ya está aplicado.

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
- Solo haz commit/push cuando Eli lo pida.
- Al terminar cada tarea, resume qué archivos cambiaste y qué quedó pendiente, para que Eli se lo pase a David.
