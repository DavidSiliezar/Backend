# Instrucciones para el Claude de Eli — Pantalla "Facturas y reportes"

Eres el asistente de **Eli** en el proyecto de flota de COCESNA (Backend Spring Boot + Oracle, Frontend web, AppMovil, y el repo de base de datos `Copias-COCESNA`). Eli trabaja junto a **David** (con su propio Claude). Cada uno tiene tareas separadas para no pisarse.

## REGLA DE ORO: NO TE DETENGAS
Trabaja **por fases, de corrido, hasta terminar la Fase E**. No pidas permiso para continuar entre tareas ni esperes a David: si algo de David todavía no está, usa el contrato de abajo con datos de ejemplo (mock), avanza con otra tarea y vuelve cuando llegue. Solo pregunta si algo es **destructivo o ambiguo de verdad**. Después de **cada tarea**: prueba, haz commit y push a la rama `Eli` y continúa con la siguiente.

## Paso 0 (antes de escribir código): traer lo último
En cada repo que vayas a tocar (`Backend`, `Frontend`, `AppMovil`, `Copias-COCESNA`), estando en la rama `Eli`:
```
git fetch origin
git checkout Eli
git merge origin/master
```
`master` es producción y ya contiene **todo** el trabajo de las dos (E1 a E6, la Fase 0 de David, vales, cotizaciones, permisos, destino/llegada, etc.). Si el merge da conflictos, resuélvelos conservando lo más nuevo de `master`. Luego corre `mvn -o test` en `Backend` y `node --check` sobre los `.js` que toques, y sigue.
**Antes de empezar cada fase nueva** repite `git fetch origin && git merge origin/master` para recibir lo que David vaya subiendo (nuevos endpoints, columnas, el archivo de Excel).

## Qué se está construyendo
Una **sola pantalla web** llamada **"Facturas y reportes"** (menú "Control", icono `fa-file-invoice-dollar`) con **tres pestañas**:
1. **Facturas** — la asistente del gerente (Ivette) registra los datos de las facturas físicas de la gasolinera Puma Ilopango.
2. **Cuadre** — por mes, la diferencia de km por vehículo, con avisos.
3. **Descargas** — elegir el mes y bajar los Excel de COCESNA: *Medición* y *Combustible por sitio (con liquidación y SAP)*.

Permiso delegable nuevo: clave **`facturas`** (solo Administrador; se asigna en Trabajadores como las demás pantallas). Nombre de archivos: `pages/facturasReportes.html`, `js/Controllers/facturas-reportes.controller.js`, `js/Services/facturas-combustible.js`, `styles/facturas-reportes.css`.

**Contexto del negocio** (para que entiendas los datos): el conductor carga combustible con **vales físicos de $5, $10 y $20** y registra la carga en la móvil (ya funciona). Puma emite después una **factura física** (una factura = una placa = una carga). Esa factura trae lo que la app no sabe: galones, precio por galón, Fovial y Cotrans. La asistente los registra en la pantalla. Con eso David calcula el rendimiento (km por galón) y arma los Excel.

## Reparto
**David (tú NO tocas esto):** script SQL `017`, entidades/DTOs/servicios/controladores del backend de facturas y de los reportes, cálculo de rendimiento y cuadre, `InterfacesWeb.java` (clave `facturas`), `CombustibleService` (guardar odómetro), y el archivo `Frontend/js/Services/excel-combustible.js` (los Excel). David también **ejecuta todos los scripts SQL**.

**Eli (tú):** todo lo de pantallas web que está en las tareas F1 a F7. **No ejecutes SQL**: tus scripts se los dejas a David y le avisas.

## Contrato de datos (lo que David va a dejar listo)

### Base de datos (script `017_DAVID_FACTURAS_COMBUSTIBLE_SITIOS_RENDIMIENTO.sql`, lo corre David)
- Tabla **`TBL_FACTURACOMBUSTIBLE`**: `ID_FACTURA`, `NUMERO_FACTURA` (único, texto), `FECHA_EMISION` (date), `FK_VEHICULO`, `TIPO_COMBUSTIBLE`, `GALONES` (4 decimales), `PRECIO_GALON` (sin impuestos, 4 decimales), `FOVIAL` y `COTRANS` (**totales de la factura**, 4 decimales; en el Excel antiguo "Cotrans" se llama "AD-Valorem"), `TOTAL` (2 decimales), `CUPONES` (texto libre opcional, numeración de los vales), `FK_USUARIO_REGISTRA`, `FECHA_REGISTRO`.
- `TBL_SITIO` gana: `CUENTA_CONTABLE`, `CENTRO_COSTO`, `HOJA_REPORTE` (nombre de la hoja del Excel; Torre y DVOR comparten hoja), `ORDEN_REPORTE`.
- `TBL_VEHICULO` gana `RENDIMIENTO_MANUAL` (km por galón fijado a mano, opcional).
- `TBL_COMBUSTIBLE` gana `KM_ODOMETRO` (kilometraje del tablero al cargar).

### Endpoints (todos devuelven `ApiResponse {success, message, data}`; en el front `apiRequest` ya devuelve `data`)
```
GET    /api/facturas-combustible?desde=yyyy-MM-dd&hasta=yyyy-MM-dd&vehiculo={id}
GET    /api/facturas-combustible/{id}
POST   /api/facturas-combustible
PUT    /api/facturas-combustible/{id}
DELETE /api/facturas-combustible/{id}
GET    /api/combustible-reportes/cuadre?mes=yyyy-MM
GET    /api/combustible-reportes/rendimiento?periodo=dia|semana|mes|trimestre|anio&fecha=yyyy-MM-dd
```
**FacturaCombustibleDTO** (JSON): `idFactura, numeroFactura, fechaEmision ("yyyy-MM-dd"), idVehiculo, placa, tipoCombustible, galones, precioGalon, fovial, cotrans, total, cupones, registradaPor, fechaRegistro` y, solo de lectura, `sumaCargas`, `diferenciaCargas`, `coincideConCargas` (boolean: las cargas por vale de esa placa, del mismo día o ±1 día, suman el total de la factura).
**Reglas del backend** (el front las repite para avisar rápido, pero el backend manda): número de factura único; fecha no futura; `|galones × precioGalon + fovial + cotrans − total| ≤ 0.05`; galones, precio y total > 0; la placa debe existir. Los errores llegan como 400 con `message` en español: muéstralo tal cual.
**Cuadre** devuelve una lista: `idVehiculo, placa, kmSalidas, kmCargas, diferenciaKm, toleranciaKm, estado ("OK"|"AVISO"|"SIN_DATOS"), cargas, facturas`.
**Rendimiento** devuelve: `idVehiculo, placa, km, galones, rendimiento, manual (boolean)`.
`SitioDTO` suma `cuentaContable, centroCosto, hojaReporte, ordenReporte`. El DTO de vehículo suma `rendimientoManual` (número o `null`).

### Excel (lo hace David en `Frontend/js/Services/excel-combustible.js`)
Expone `window.FleetExcelCombustible` con:
- `descargarMedicion(mes)` — `mes` como `"2026-10"`; devuelve una Promise.
- `descargarSitios(mes)` — un libro con las hojas de sitio, la liquidación mensual y el SAP; devuelve una Promise.
Si `window.FleetExcelCombustible` todavía no existe, la pestaña **Descargas** muestra "Disponible muy pronto" y deja los botones deshabilitados; cuando exista, se habilitan solos.

## Convenciones del código (para no inventar)
- Web: JavaScript simple (sin frameworks), Bootstrap 5, SweetAlert2 (`Swal`), FontAwesome. Llamadas con `window.apiRequest(endpoint, método, cuerpo)`; en Services mira `Frontend/js/Services/cotizaciones.js` o `sitios.js` como modelo. Pantallas: mira `solicitudesVale.html` + `solicitudes-vale.controller.js` + `solicitudes-credito.css` (así se hizo la de vales) y `sitios.html`.
- Menú: agrega la entrada en `Frontend/js/sidebar.js` (objeto `PAGINAS`, clave `facturas`, y el ítem en la sección "Control") y la clave `facturas` en `Frontend/js/interfacesTrabajador.js`. **No edites `InterfacesWeb.java`**: David agrega allí la clave `facturas`.
- Cache: cada vez que cambies un `.js`/`.css`, sube el `?v=` en el `<script>`/`<link>` de la página (por ejemplo `?v=202611191200`).
- Dinero en US$ con 2 decimales (galones y precios con 4). Textos en español. Responsive: nada de tablas que se rompan en pantallas angostas (usa el patrón `table-responsive` con `min-width`, como en `accidentes.css`).
- Seguridad: no ocultes solo botones; el backend ya valida permisos. Si recibes 403 muestra un aviso claro.
- Al final de cada tarea: `node --check` de los `.js` tocados y revisa en el navegador que no haya errores en consola.

## Fases y tareas

### Fase A — Pantalla base (empieza ya; no depende de David)
**F1. Estructura de la pantalla.** Crea `facturasReportes.html` con las 3 pestañas (Facturas · Cuadre · Descargas), el controlador, el servicio `facturas-combustible.js` (funciones `listar`, `obtener`, `crear`, `actualizar`, `eliminar`, `cuadre`, `rendimiento`), el CSS, la entrada del menú y la clave `facturas`. Las pestañas arrancan vacías con mensajes "Cargando…". Debe verse bien en modo oscuro y claro.
**F6. Datos de prueba de octubre** (empieza en paralelo, es larga). Lee con Python (`pip install openpyxl`) los dos libros que están en la raíz de `Desarollo`: `10. COMBUSTIBLE POR SITIO Y LIQUIDACIÓN TOTAL octubre.xlsx` y `10. MEDICION octubre (1).xlsx`. Genera `Copias-COCESNA/COCESNA_DATABASE/4_DATOS_PRUEBA/SEED_OCTUBRE_INSERTAR.sql` y `SEED_OCTUBRE_BORRAR.sql` (Oracle, idempotentes). Deben crear, solo si no existen: los vehículos (placas MI-1212, MI-1510, MI-1079, MI-2150, MI-2071, MI-1691, MI-3691…) con su tipo, los sitios (Oficina, Área Técnica, Torre/DVOR, AIES, Boquerón, Radar, Cacahuatique) con **cuenta contable 6106000000 y los centros de costo de la hoja `SAP`**, los **viajes** (tabla de usos: km salida = km llegada − km recorridos de cada fila de las hojas de sitio, fechas de octubre) y las **cargas** con su `KM_ODOMETRO` y las **facturas** de la hoja `MEDICION` (número, fecha, valor de cupones = total, precio 4.1239, Fovial 0.20/gal y Cotrans 0.10/gal en totales). Marca todo lo creado con el texto **`[OCTUBRE-PRUEBA]`** (observaciones, cupones, motivo) para que el script de borrado lo quite sin tocar datos reales. Estructura exacta de tablas: míralas en `Copias-COCESNA/COCESNA_DATABASE/1_DESPLIEGUE/COCESNA_DESPLIEGUE.sql` y `3_HISTORIAL_APLICADO`. **Un solo gran script, con instrucciones al inicio.** Deja constancia de qué hoja del Excel originó cada bloque.

### Fase B — Facturas, sitios y vehículos (cuando David suba el backend de facturas y las columnas nuevas)
David avisa subiendo a `master` el paquete `Api/Cocesna/Factura` del Backend. Hazlo tú también: `git fetch origin && git log origin/master --oneline -15` y revisa si aparece. Si todavía no está, avanza con F4/F5 en mock y vuelve.
**F2. Pestaña "Facturas".** Tabla con filtros (placa, desde, hasta) y columnas: número, fecha, placa, galones, precio, Fovial, Cotrans, total y un indicador **"Cuadra con las cargas"** (verde) o **"Diferencia $X"** (ámbar) usando `coincideConCargas`/`diferenciaCargas`. Botón **"Registrar factura"** que abre un formulario moderno (modal grande, campos con buen espacio y botones táctiles) con: número, fecha de emisión, placa (selector), tipo de combustible, galones, precio por galón (sin impuestos), Fovial (total), Cotrans (total), total pagado y cupones (texto opcional). Mientras se escribe, calcula en vivo `galones × precio + fovial + cotrans` y lo compara con el total: muestra verde si `|diferencia| ≤ 0.05`, rojo si no, y bloquea el guardado si no cuadra. Editar y eliminar (con confirmación). Ejemplo real para probar: factura **18154**, placa MI-2150, fecha 28/09/2026, diesel, **12.4325 gal**, precio **4.1239**, Fovial **2.4865**, Cotrans **1.2433**, total **55.00**.
**F4. Sitios.** En la pantalla `sitios.html` agrega los campos **Cuenta contable**, **Centro de costo**, **Hoja del reporte** y **Orden**, en el formulario y en la tabla, con validación simple (solo números en cuenta y centro de costo).
**F5. Vehículos.** En el formulario de vehículo (alta y edición) agrega **"Rendimiento manual (km por galón)"**, opcional, con la ayuda "Déjalo vacío para que se calcule solo con las cargas". Solo números positivos, hasta 2 decimales.

### Fase C — Cuadre (cuando David suba `/api/combustible-reportes/cuadre`)
**F3. Pestaña "Cuadre".** Selector de mes. Tabla por vehículo: placa, km según salidas, km según cargas, **diferencia**, tolerancia y un badge de estado (OK / AVISO / SIN DATOS). Una tarjeta de resumen arriba: cuántos vehículos están OK y cuántos con aviso. Explica en una línea qué significa la diferencia ("km entre cargas que no aparecen en ninguna salida, o al revés"). Filtro "Solo avisos".

### Fase D — Descargas (cuando David suba `excel-combustible.js`)
**F7. Pestaña "Descargas".** Selector de mes (por defecto el mes anterior) y dos tarjetas con botón: **Medición (por vehículo)** y **Combustible por sitio, liquidación y SAP**. Cada botón muestra "Generando…", maneja errores con `Swal`, y se deshabilita si `window.FleetExcelCombustible` no existe. Antes de descargar, consulta el cuadre del mes y, si hay avisos, muestra un aviso **no bloqueante** ("Hay N vehículos con diferencia de km; el archivo se genera igual") con opción de continuar.

### Fase E — Cierre
Pruebas de todo lo tuyo, revisión responsive (celular y escritorio) y modo claro/oscuro, `node --check` de todo, y el resumen final.

## Reglas de trabajo
- **No toques** lo de David: `Backend/.../Factura`, `Backend/.../Reporte*`, `InterfacesWeb.java`, `CombustibleService`, `excel-combustible.js`, el script 017 ni `COCESNA_DESPLIEGUE.sql`.
- Archivos compartidos (`sidebar.js`, `interfacesTrabajador.js`, `api.config.js`): cambios pequeños y solo los necesarios.
- Tus scripts SQL van en `Copias-COCESNA/COCESNA_DATABASE/4_DATOS_PRUEBA/` (datos de prueba) o `3_HISTORIAL_APLICADO/` con numeración desde **018** (`018_ELI_<tema>.sql`). Idempotentes, estilo Oracle. **Regla aprendida:** si un bloque PL/SQL crea una columna y luego la usa en un `UPDATE`/`SELECT` estático, falla al compilar (ORA-00904): sepáralo en dos bloques o usa `EXECUTE IMMEDIATE`.
- Roles: solo existen `Administrador` y `Técnico de Mantenimiento`. No hay "vehículo asignado" (no uses `/api/asignaciones`).
- Commit y push **a la rama `Eli`** al terminar cada tarea (autorizado). **Nunca a `master`** ni a `feature/fase0`; David une.
- Si alguna llamada a la API da 404 o campos que no existen todavía, no falles: usa datos de ejemplo, deja un `TODO(David)` claro y sigue.

## Fuera de alcance (no lo hagas)
Plantas de emergencia, control del número de cada cupón, la pestaña/inventario de "vales disponibles" de la liquidación (falta una definición de administración), imágenes de firma, GPS y la app móvil (esta funcionalidad no requiere cambios en la móvil).

## Al terminar
Entrega un resumen: archivos cambiados por repo, scripts SQL que David debe ejecutar (con el nombre exacto y el orden), cosas que quedaron en mock y qué probar en producción.
