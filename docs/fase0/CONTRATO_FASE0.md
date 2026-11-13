# Contrato Fase 0 (David y Eli)

Hecho por David. Eli: lee esto antes de tocar nada. Si algo no te sirve, avisa a David; **no cambies tablas ni entidades de Uso/Sitio por tu cuenta**.

## 1. Roles
Solo existen dos roles en la base de datos:
- `Administrador`
- `Técnico de Mantenimiento` (es el técnico; absorbe al antiguo Conductor)

El rol `Conductor` ya no existe. En el backend se usa `hasRole('Técnico de Mantenimiento')` donde antes decía `Conductor`.
En la móvil, el técnico entra al flujo de campo (carpeta `AppMovil/pages/conductor`, el nombre se mantiene por ahora); el administrador entra a `pages/admin`. En la web ambos pueden entrar (el técnico ve las interfaces que el admin le delegue).

Pendiente que NO se tocó (es de Eli): `CreditoMinimoService` y `MantenimientoRecordatorioService` todavía comparan con el texto "Conductor" (queda sin efecto, no rompe nada).

## 2. Tablas nuevas (script `010_FASE0_ROLES_SITIOS_USO_ACSA.sql`, ya ejecutado; está en el repo `Copias-COCESNA`, `COCESNA_DATABASE/3_HISTORIAL_APLICADO`)
Código publicado en la rama `feature/fase0` de `Backend`, `Frontend` y `AppMovil`.
| Tabla | Para qué |
|---|---|
| `TBL_SITIO` | Destinos fijos, sin mapa. Campos: `ID_SITIO`, `NOMBRE` (único), `ACTIVO`, `FECHA_CREACION` |
| `TBL_USOVEHICULO` | Una fila por salida: vehículo, sitio, km y hora de salida/llegada, nivel de combustible (`E`, `1/4`, `1/2`, `3/4`, `F`), observaciones, firma de autorización, `ESTADO` (`EN_USO` o `CERRADO`), quién registró y quién cerró |
| `TBL_USOCONDUCTOR` | Conductores de cada uso (uno o varios): usuario, iniciales aeronáuticas, firma de salida y de llegada, `ES_PRINCIPAL` |

Reglas de la base de datos:
- Un vehículo solo puede tener **un uso `EN_USO`** a la vez (índice único).
- Todo vehículo con `EN_USO` tiene conductores en vivo; si no hay uso abierto, "Sin conductor".
- `TBL_ASEGURADORA` ahora tiene la fila `ACSA` y todos los vehículos quedan con aseguradora `ACSA`. El teléfono y responsable de ACSA son placeholders ("Por definir", `0000-0000`).

## 3. Entidades Java (ya creadas y compilando)
- `Api.Cocesna.Sitio.Entity.SitioEntity` + `SitioRepository`
- `Api.Cocesna.Uso.Entity.UsoVehiculoEntity`, `UsoConductorEntity` + `UsoVehiculoRepository`
  (`findByEstado("EN_USO")`, `findFirstByVehiculo_IdVehiculoAndEstado`, `findFirstByConductores_Usuario_IdUsuarioAndEstado`)

## 4. Endpoints (D1 ya implementado en `feature/fase0`)
Todos requieren sesión. Roles: Administrador y Técnico de Mantenimiento, salvo donde se indica. Respuestas con el `ApiResponse` de siempre (`success`, `message`, `data`).

| Método y ruta | Qué hace |
|---|---|
| `GET /api/sitios?soloActivos=true` | Lista de sitios |
| `POST /api/sitios`, `PUT /api/sitios/{id}`, `DELETE /api/sitios/{id}` | Alta, edición y baja. **Solo Administrador.** No se elimina un sitio con usos (se desactiva) |
| `GET /api/usos/disponibles` | Vehículos sin uso abierto y que no están en Mantenimiento |
| `GET /api/usos/activos` | Todos los usos abiertos: conductores en vivo por placa (lista de vehículos y GPS) |
| `GET /api/usos/activo` | Uso abierto del usuario autenticado; `data = null` si no tiene destino activo |
| `GET /api/usos/{id}` | Un uso |
| `GET /api/usos?vehiculo=&sitio=&desde=yyyy-MM-dd&hasta=yyyy-MM-dd` | Historial filtrable (lo usará el Excel de Eli) |
| `POST /api/usos` | Registrar salida. Cuerpo: `idVehiculo`, `idSitio`, `destinoMision`, `kmSalida`, `nivelCombustible` (`E`, `1/4`, `1/2`, `3/4`, `F`), `observaciones`, `firmaAutorizacionBase64` (opcional), `conductores[]` con `idUsuario`, `iniciales`, `firmaBase64`. El usuario autenticado debe ir en `conductores` (es el principal, con firma) |
| `PATCH /api/usos/{id}/cerrar` | Registrar llegada. Cuerpo: `kmLlegada`, `nivelCombustible`, `observaciones`, `firmas[]` con `idUsuario` y `firmaBase64`. Lo cierra un conductor del uso o un administrador |
| `GET /api/usos/conductores` | Usuarios activos sin vehículo en uso (solo `idUsuario` y `nombre`), para agregar acompañantes |

Reglas que aplica el backend: un vehículo solo puede tener un uso abierto; un usuario solo puede estar en un uso abierto a la vez; km de salida no menor al último del vehículo; km de llegada no menor al de salida; al salir el vehículo pasa a "En uso" y al cerrar vuelve a "Operativo" y su kilometraje se actualiza. Las firmas llegan como PNG en base64 y se guardan en Cloudinary (carpeta `cocesna/firmas`). Cada cambio avisa por WebSocket a `/topic/usos` y `/topic/sitios`.

Eli: para E6 (Excel y reportes) usa `GET /api/usos` con sus filtros. No dependas de nada más de aquí.

## 4b. D2 (flujo móvil) — qué cambió y qué debe saber Eli
- **Sin vehículo asignado.** Los reportes de falla e incidente ahora se hacen sobre el vehículo que el técnico tiene **en uso**. `FallaService.crear` acepta al conductor de un uso abierto de ese vehículo (la asignación antigua sigue valiendo para datos viejos). Los accidentes se ligan directo a `fkVehiculo` y `fkUsuario`; `fkAsignacion` ya es opcional.
- **Script nuevo `010_B_ACCIDENTE_VEHICULO_Y_USUARIO.sql`** (Copias-COCESNA): agrega `FK_VEHICULO` y `FK_USUARIO` a `TBL_ACCIDENTE`, vuelve opcional `FK_ASIGNACION` y cambia su FK a `ON DELETE SET NULL` (antes borraba el accidente al borrar la asignación). **David lo ejecuta**; Eli no.
- **Móvil.** Nuevas pantallas `pages/conductor/destino.html` (destino → vehículo → documentos de salida con firma) y `llegada.html`. El inicio muestra "Elegir destino" o el vehículo en uso. `vehiculo.html` es la ficha y solo existe con un destino activo. Nuevos archivos `js/Services/uso.js` (`FleetUso`) y `js/firma.js` (`FleetFirma`).
- **Para Eli (E1, vales):** el botón "Solicitar vale" de la ficha enlaza a `combustible.html#solicitar`. Cuando rehagas el flujo de vales, usa `FleetUso.sincronizar()` (devuelve `{ uso, vehiculo }` y deja el vehículo en `sessionStorage.fleet_vehiculo_activo`) en lugar de buscar asignaciones. Las pantallas `combustible.html`, `agregar-combustible.html`, `solicitudes-credito.html` y `mantenimiento.html` de la móvil todavía buscan el vehículo por asignación: son tuyas (E1 y E3) y no las toqué.

## 4c. D3 y D4 — qué cambió
- **Sitios (web).** Nueva pantalla `pages/sitios.html` (solo administrador, en el menú "Administración"): agregar, editar, activar/desactivar y eliminar sitios. Archivos: `js/Services/sitios.js`, `js/Controllers/sitios.controller.js`, `styles/sitios.css`. `sidebar.js` tiene la entrada nueva (archivo compartido: un cambio mínimo).
- **Vehículos (web).** Sin "vehículo asignado": la columna **Conductor en uso** muestra en vivo quién lo tiene (o "Sin conductor") desde `GET /api/usos/activos` y se actualiza con el tema `/topic/usos`. Se quitó la ficha "Mi vehículo", la columna "Crédito del mes", el crédito mensual al agregar y los créditos de la ficha. La aseguradora es fija (**ACSA**, solo lectura) y la póliza pide su vencimiento (anual).
- **Matrícula.** Formato `MI-####` (3 a 6 dígitos): validación en el backend (`VehiculoDTO`, `VehiculoService`) y en `validaciones.js` / `Services/vehiculos.js` (web y móvil). Una matrícula antigua con otro prefijo se sigue mostrando como está.
- **Vehículos (móvil admin).** Tarjetas rediseñadas (matrícula, estado, modelo y conductor en vivo). Se quitó "Asignar persona" y los créditos del detalle.
- **GPS (D5).** Debajo del mapa, web (`gps.html`) y móvil admin, hay un panel **Conductores en vivo** por matrícula (conductores, sitio, hora de salida y "hace X min") más los vehículos disponibles. Usa `GET /api/usos/activos` y `/api/usos/disponibles`, se actualiza con `/topic/usos` y cada 30 s. Archivos: `js/Controllers/gps-conductores.controller.js` (web y móvil).
- **Código que queda sin uso (se borra en D6):** en `vehiculos.controller.js` web, las funciones del antiguo desplegable de conductor (`seleccionarConductorDropdown`, `actualizarConductorVehiculoEnDB`, `cargarConductoresEnSelect`, etc.), y `Asignacionvehiculo` en el backend.

## 4d. D6 — asignaciones: qué se quitó y qué queda
**Hecho (lo mío):** ya nada de Vehículos, Trabajadores, Accidentes, GPS ni de las pantallas de inicio, reportes y falla/incidente depende de `/api/asignaciones`.
- `obtenerVehiculos()` / `obtenerVehiculo()` (web y móvil) ya no leen asignaciones: el conductor de un vehículo sale de `GET /api/usos/activos` (campos `conductor`, `fkUsuarioConductor`, `idUso`, `sitioActual`; el estado pasa a "En uso" si tiene uso abierto).
- `obtenerTrabajadores()` (web y móvil): "su vehículo" es el que tiene en uso ahora.
- Accidentes (web y móvil): se envían `fkVehiculo` y `fkUsuario`; ya no se necesita `fkAsignacion`.
- Se borró `asignarConductorVehiculo` y el desplegable de conductor de la tabla de vehículos; en la móvil, `inicio.controller.js` (sin uso).

**Pendiente, y NO se puede borrar todavía:** el módulo `Asignacionvehiculo` (backend, tabla `TBL_ASIGNACIONVEHICULO`) sigue existiendo porque lo usan las partes de Eli:
- Backend: `Combustible`, `Credito`, `CreditoMinimoService`, `SolicitudCredito`, `MantenimientoRecordatorioService`, `Registromantenimiento` (repositorio).
- Web: `combustible.js`, `programacion.js`, `exportador.js`. Móvil: `combustible.controller.js`, `registro-combustible.controller.js`, `mantenimiento-conductor.controller.js`, `Services/combustible.js`, `Services/mantenimientos.js`.
- Legado que David quita al final junto con el módulo: el respaldo por asignación en `FallaService`, la columna/relación `asignacion` de accidentes, las listas `asignaciones` en `VehiculoEntity` y `UsuarioEntity`, y el tema `asignaciones` del tiempo real.

**Cuando Eli termine E1, E2, E3 y E6 sin usar asignaciones, avisa a David:** él borra el módulo, ajusta las pruebas de `FallaService` y entrega el script SQL para quitar `TBL_ASIGNACIONVEHICULO`.

## 5. Archivos compartidos (solo tocar de uno en uno, avisando)
`InterfacesWeb.java`, `sidebar.js`, `menu.js`, `interfacesTrabajador.js`, `api.config.js`, `COCESNA_DESPLIEGUE.sql`.
Cada quien guarda su SQL en `Copias-COCESNA/COCESNA_DATABASE/3_HISTORIAL_APLICADO/` (numerado: David 010, Eli 011 en adelante); al final David actualiza el despliegue completo.
