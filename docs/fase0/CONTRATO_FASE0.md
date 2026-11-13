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

## 4. Endpoints que David construirá (para que Eli sepa qué esperar)
| Método y ruta | Qué hace |
|---|---|
| `GET /api/sitios` | Lista de sitios activos |
| `POST /api/sitios` (admin) | Agregar sitio |
| `GET /api/usos/disponibles` | Vehículos sin uso abierto |
| `POST /api/usos` | Registrar salida (vehículo, sitio, km, nivel, conductores con iniciales y firma) |
| `GET /api/usos/activo` | Uso abierto del usuario autenticado (ficha del vehículo) |
| `PATCH /api/usos/{id}/cerrar` | Registrar llegada (km, nivel, firmas) |
| `GET /api/usos?vehiculo=&sitio=&desde=&hasta=` | Historial filtrable (lo usará el Excel de Eli) |

Hasta que David avise "D1 listo", Eli **no depende** de estos endpoints; solo el trabajo E6 (Excel y reportes) los necesita.

## 5. Archivos compartidos (solo tocar de uno en uno, avisando)
`InterfacesWeb.java`, `sidebar.js`, `menu.js`, `interfacesTrabajador.js`, `api.config.js`, `COCESNA_DESPLIEGUE.sql`.
Cada quien guarda su SQL en `Copias-COCESNA/COCESNA_DATABASE/3_HISTORIAL_APLICADO/` (numerado: David 010, Eli 011 en adelante); al final David actualiza el despliegue completo.
