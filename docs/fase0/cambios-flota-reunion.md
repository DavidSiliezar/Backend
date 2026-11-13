# Cambios propuestos – Sistema de flota (para reunión con ingenieros)

## INTERFAZ VEHICULOS
- No debe haber "vehículo asignado", cualquiera puede utilizarlo.
- Por lo tanto, la ficha de "mi vehículo" se quita; solo si tiene un destino debe mostrarse la ficha, permitiendo poner un reporte de falla, reporte de incidente y solicitud de crédito (vale).
- Quitar columna "crédito del mes" de la lista.
- Arreglar validación de matrícula: quitar P y poner MI.
- ¿Tienen solo una aseguradora y un taller al que van?
- ¿La póliza se vence? Si no, quitar eso al agregar vehículo.
- Quitar el agregar crédito mensual de combustible.
- Remodelar las cards.
- En la columna de conductor, mostrar y actualizar en tiempo real el usuario de quien tiene ese vehículo en uso; si no hay nadie, que diga "Sin conductor".
- Reporte de vehículos.

## INTERFAZ DE GPS
- Agregar abajo, en tiempo real, los conductores que están utilizando tal vehículo (por placa).

## INTERFAZ DE MANTENIMIENTOS
- En recordatorios quitar el consumo de créditos; que los otros se puedan personalizar, pero con opción de semestral, trimestral, etc.
- En la parte de programar, al seleccionar el vehículo se debe avisar a todos los conductores.
- Ya no más créditos en mantenimiento.

## INTERFAZ DE TALLERES Y ASEGURADORAS
- ¿Tienen solo una? En caso de ser así, se quita el CRUD.

## INTERFAZ DE COMBUSTIBLE
- ¿Cuál es el flujo correcto de los vales de combustible?
- En el registro, ¿quieren ver solo la cantidad del vale o también lo equivalente a galonaje?

## INTERFAZ DE GASOLINERAS
- Quitamos esta interfaz.

## INTERFAZ DE ACCIDENTES
- Se mantiene.

## INTERFAZ DE REPORTE DE FALLAS
- Se mantiene.

## INTERFAZ DE CRÉDITOS
- Se quita la parte de créditos de mantenimientos.
- Quizá esta interfaz ya no esté, ya que se verán los vales en la parte de combustible.

## INTERFAZ DE SOLICITUDES DE VALES (CRÉDITOS)
- El conductor en la móvil (pendiente de definir).

## INTERFAZ DE TRABAJADORES
- El admin decide si otro admin puede tener acceso a todas las interfaces; en la de trabajadores puede definir si es modo lectura o editable, y cambiarlo más tarde.
- Revisar si otro admin puede cambiar sus propios permisos de interfaces o los de otro admin.

---

# CORRECCIONES (segunda ronda, respuestas de la reunión)
- Las pólizas se vencen cada año; solo hay una aseguradora (**ACSA**) y se mantiene solo con una.
- Cuando se hace mantenimiento y va al correctivo, si es un solo paquete, que se permita subir una imagen del reporte de lo que le han hecho al vehículo.
- Se quita el rol de conductor y pasa a unirse con técnico: quedan solo **técnico** y **admin**.
- Formato de uso de vehículo y entrada/salida se **unifican**; hay que ver la parte de digitalizar firmas. En la parte de conductor, que se pueda agregar más de uno.
- El combustible se maneja por **dinero** y no por galón.
- Alguien revisa los carros y pone un listado de las placas y la cantidad de dinero que necesita cada uno; esto va directamente a solicitud de vales a Clarita, ella lo acepta (da el vale firmado). Clarita también elige si se lo da otra persona y no al que lo solicitó.
- Los vales de combustible son de **5, 10 y 20** (denominaciones fijas): el monto por vehículo se arma con esos vales.
- Siempre agregar vehículos.
- Pensar en reportes generales con buen filtrado por sitios, donde se pueda ver kilometrajes, etc.
- No es solo un taller: cotizan y se van al más barato.
- Ya hay sitios fijos y se pueden agregar más, **sin mapa** porque limita mucho.
- Las iniciales son las de ellos en alfabeto aeronáutico.
- Los datos que llenemos en el sistema/app se extraen a un formato específico en documento Excel.
- Cambiar el footer.

## Anexo: formatos Excel analizados
- "Control Uso de Vehículos": Iniciales, Vehículo, Destino/Misión, Hora salida, Hora llegada, Fecha, Firma de autorización, Observaciones.
- "Control de Salida" (una hoja por placa y mes; placas MI-1079, MI-1212, MI-1510, MI-1691, MI-2071, MI-2150): Fecha, Km salida, Hora, Conductor designado, Viaje (de/a), Km llegada, Hora, Firma, Nivel de combustible (E-F), Observaciones.

---

# FLUJO MÓVIL: INICIO DE SESIÓN → DESTINO → VEHÍCULO → DOCUMENTOS

1. El usuario (técnico) inicia sesión en la móvil.
2. Entra a la interfaz **Destino** y elige un sitio de la lista fija (sin mapa; se pueden agregar sitios).
3. Al elegir destino, el sistema **le pide un vehículo**: solo se muestran los disponibles (los que no están en uso), con placa MI-####.
4. Debe **llenar los documentos de salida** (bitácora unificada de uso + entrada/salida):
   - Kilometraje de salida, hora y fecha (automáticas, editables solo por admin)
   - Destino / misión
   - Nivel de combustible (E, 1/4, 1/2, 3/4, F)
   - Conductor(es): el usuario y la opción de **agregar más de uno**
   - Iniciales en alfabeto aeronáutico
   - Observaciones
   - **Firma digital** (lienzo táctil, se guarda como imagen)
5. Al confirmar, el vehículo queda **"en uso"**: en la lista de vehículos y en el GPS aparece el conductor en tiempo real.
6. Se muestra la **ficha del vehículo** (solo mientras hay destino activo) con: reporte de falla, reporte de incidente y solicitud de vale.
7. Al regresar: **cierre de uso** con km de llegada, hora, nivel de combustible y firma. El vehículo vuelve a "Sin conductor".
8. Todo se guarda y se puede **exportar a Excel** en el formato oficial (una hoja por placa y mes).

Casos a resolver: olvidó cerrar el uso (cierre por admin), vehículo ya en uso (bloquear), km de llegada menor al de salida (validar), sin conexión (guardar y sincronizar).

---

# REPARTO DE TRABAJO: DAVID y ELI

## Reglas para no perdernos
- **Fase 0 juntos** (antes de separarse): unir roles en técnico/admin, acordar el contrato de la API de "Uso de vehículo" (endpoints y campos) y la migración SQL. Sin esto, uno bloquea al otro.
- Cada quien trabaja en **su rama** (`feature/david-...`, `feature/eli-...`) y en carpetas de módulo propias; se une a main al terminar cada bloque.
- **Archivos compartidos** (solo se editan en Fase 0 y en la integración final, y de uno en uno): `InterfacesWeb.java`, `sidebar.js`, `menu.js`, `interfacesTrabajador.js`, `api.config.js`, `COCESNA_DESPLIEGUE.sql`. Cada quien deja su SQL en un archivo propio (`migracion_david.sql`, `migracion_eli.sql`).
- Sincronización corta cada día: qué terminé, qué toco mañana, qué necesito del otro.
- Lo que depende del otro se marca como **[depende de ...]** y se deja para el final.

## FASE 0 (los dos, juntos)
- [ ] Roles: quitar conductor, quedar técnico y admin (Backend `Rol`, `AuthService`, `InterfacesWeb`, menús web y móvil)
- [ ] Contrato API de Uso de vehículo y sitios
- [ ] Migración base: tabla de uso, sitios, ACSA fija

## DAVID — Uso de vehículos, sitios, vehículos y GPS
| # | Tarea | Capa |
|---|-------|------|
| D1 | Módulo **Uso de vehículo** (salida/llegada, varios conductores, firma, nivel de combustible, iniciales aeronáuticas) | Backend |
| D2 | **Flujo móvil** destino → vehículo → documentos → firma → ficha → cierre | AppMovil |
| D3 | **Sitios fijos** (lista y agregar, sin mapa) | Backend + web |
| D4 | **Vehículos**: quitar asignado, conductor en vivo ("Sin conductor"), matrícula MI, remodelar cards, siempre agregar, póliza anual con ACSA fija | Backend + web + móvil |
| D5 | **GPS**: conductores en tiempo real por placa | Web + móvil |
| D6 | Eliminar módulo `Asignacionvehiculo` y sus usos [depende de D1 y D4] | Backend |

## ELI — Combustible, vales, mantenimiento, permisos y reportes
| # | Tarea | Capa |
|---|-------|------|
| E1 | **Combustible por dinero** (quitar galonaje y precio) y flujo de **vales**: lista de placas y montos → Clarita aprueba, firma y elige a quién entregar | Backend + web + móvil |
| E2 | **Limpieza de créditos**: quitar crédito del mes, crédito mensual, créditos de mantenimiento, interfaz de gasolineras | Backend + web + móvil |
| E3 | **Mantenimiento**: recordatorios personalizables (mensual, trimestral, semestral...), aviso a todos los técnicos al programar, imagen del reporte en correctivo | Backend + web + móvil |
| E4 | **Talleres con cotizaciones** (comparar y elegir el más barato) y quitar CRUD de aseguradoras | Backend + web |
| E5 | **Permisos entre admins** (lectura / editable, quién puede cambiar permisos) | Backend + web |
| E6 | **Exportar a Excel** en el formato oficial, **reportes** por sitio y kilometraje, y **footer** común [depende de D1] | Backend + web |

## INTEGRACIÓN (los dos, al final)
- [ ] Menús, sidebar y permisos finales (archivos compartidos)
- [ ] Unir migraciones SQL en `COCESNA_DESPLIEGUE.sql`
- [ ] Pruebas del flujo completo: login → destino → vehículo → documentos → uso → vale → cierre → Excel
- [ ] Actualizar o borrar tests de créditos, gasolineras y asignación

## Orden sugerido
Fase 0 → D1 y E1 en paralelo → D2, E2, E3 en paralelo → D3 a D5 y E4, E5 → D6 y E6 → integración.
