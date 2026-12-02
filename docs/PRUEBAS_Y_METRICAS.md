# Pruebas y métricas de calidad – Caso 9 Títulos Universitarios

Validación de los cambios de roles y funciones con las tres herramientas del curso:

- **Selenium** (calidad);
- **OWASP ZAP** (seguridad);
- **GitLab CI** (DevOps / CI-CD).

Se complementan con:

- **pruebas automáticas MockMvc**, que validan cada regla en el servidor;
- **el medidor ISO/IEC 25010** (`metricas/MedirMetricas.java`);
- **JaCoCo**, para medir la cobertura (mantenibilidad).

Todas las cifras de este documento salen de corridas reales del 30-nov-2026. La evidencia está en `caso9_titulos/evidencias_calidad_seguridad/`.

---

## 1. Resumen

| Herramienta | Qué valida | Resultado |
|---|---|---|
| MockMvc (JUnit, H2) | Reglas del servidor: roles, aislamiento, flujo del título, contraseñas, compartir, PDF/A, carga masiva | **104 / 104** |
| Selenium (Chrome) | Flujos completos en el navegador, tiempos de carga y usabilidad | **20 / 20** pruebas; 19 de 20 flujos sin observaciones |
| Medidor ISO 25010 (contra el `.war` y MySQL) | Corrección funcional, confidencialidad, integridad, superficie, errores y tiempos | **100 %** en todas las métricas; 0 errores 5xx en 642 peticiones |
| OWASP ZAP (Docker, con sesión por rol) | Escaneo pasivo y activo de vulnerabilidades | ZAP_RESUMEN |
| JaCoCo | Cobertura y complejidad del código | **89,4 %** de líneas y **71,1 %** de ramas |
| GitLab CI | Ejecuta todo lo anterior en cada push | `.gitlab-ci.yml` listo y validado; **todavía no ha corrido en GitLab** |

---

## 2. Pruebas que validan cada cambio

| Cambio | MockMvc | Selenium | Medidor ISO 25010 | ZAP |
|---|---|---|---|---|
| Cinco roles y matriz de permisos | `RolesYFlujoTest.matrizDePermisos` | `inicioDeSesion`, `perfilYCerrarSesion` | 20 casos HU-ROL (confidencialidad) | Escaneo con Secretario y con Administrador Local |
| Aislamiento entre universidades | `AlcanceUniversidadTest` (16) | `aislamientoEntreUniversidades` | 3 casos HU-AISLAM | — |
| El Administrador General registra la universidad con su Administrador Local | `universidadConAdministradorLocal` | `universidadConAdministradorLocal` | HU-ROL | — |
| Flujo preparar → devolver → corregir → firmar | `devolverCorregirYFirmar`, `tituloNuevoQuedaPendiente` | `devolverYCorregir`, `rectorFirma` | HU-FLUJO, HU-FIRMA | Escaneo activo de los formularios de títulos |
| Vista previa (BORRADOR) del diploma | `vistaPrevia` | — | HU-FIRMA (vista previa) | — |
| Contraseña inicial con cambio obligatorio | `CuentasYCompartirTest.contrasenaInicial`, `administradorCambiaContrasena` | `primerInicioYVerClave` | 4 casos HU-PERFIL | — |
| Mostrar/ocultar la contraseña | — | `primerInicioYVerClave` | — | — |
| Perfil y cierre de sesión único | `cerrarSesion`, `cerrarSesionSoloEnPerfil` | `perfilYCerrarSesion` | HU-PERFIL, HU-LOGIN | — |
| Compartir título y PDF público | `compartirTitulo`, `noCompartirAjeno` | `compartirTitulo` | 2 casos HU-COMPARTIR | `/verificar/**` en el escaneo |
| PDF/A-2B | `pdfA` | — | HU-PDFA | — |
| Carga masiva con vista previa y universidad propia | `CargaMasivaControllerTest.vistaPreviaYConfirmacion` | `cargaMasivaConVistaPrevia` | 4 casos HU-EP07-01 | Escaneo de `/graduados/carga-masiva` |
| Facultad con Rector nuevo | `facultadConRectorNuevo` | `facultadConRectorNuevo` | HU-CAT | — |
| Titular a todos sin duplicar | `titularTodos` | `titularGraduadosSinTitulo` | 2 casos HU-TIT | — |
| Estadísticas: general sin títulos; local con la emisión de su universidad | `estadisticasGenerales`, `estadisticasDeMiUniversidad`, `estadisticasSoloDeSuUniversidad` | tiempo de carga de `/estadisticas` | tiempo de `/estadisticas` | — |
| Mi universidad (datos, facultades y carreras en una pantalla, sin elegir universidad) | `miUniversidadSoloMuestraLaPropia`, `facultadSeCreaEnLaUniversidadPropia` | `facultadConRectorNuevo` | HU-CAT | — |
| Auditoría por universidad | `auditoriaPorUniversidad`, `AuditoriaTest` (7) | `auditoria` | 5 casos HU-09-01 | — |
| Frontend: footer al final y Perfil del graduado en la barra | — | `footerYNavegacionDelGraduado` | — | — |
| XSS corregido (V01) | `escapeJavaScript` | — | Casos SEC-S08 de XSS (ahora OK) | Alertas de XSS persistente y reflejado |
| Error 500 al borrar una universidad corregido (V07) | `borrarUniversidadConDatos` | — | HU-CAT (ahora OK) | — |

## 3. Pruebas que faltaban y se agregaron

**Selenium** (`CalidadSeleniumTest`, de 10 a 20 pruebas):
1. `devolverYCorregir`: el Rector devuelve el título con un motivo y el Secretario lo corrige.
2. `compartirTitulo`: el graduado genera el enlace público y la página se abre sin sesión.
3. `perfilYCerrarSesion`: los cinco roles tienen Perfil y no hay otro botón de cerrar sesión.
4. `universidadConAdministradorLocal`: el Administrador General registra una universidad con su Administrador Local.
5. `primerInicioYVerClave`: la cuenta nueva cambia su contraseña en el primer inicio; prueba el botón «Mostrar / Ocultar».
6. `facultadConRectorNuevo`: el Administrador Local crea la facultad y su Rector en el mismo formulario.
7. `titularGraduadosSinTitulo`: el botón crea los títulos que faltan y no duplica.
8. `cargaMasivaConVistaPrevia`: la vista previa no guarda nada; al confirmar, solo se importan las filas válidas.
9. `footerYNavegacionDelGraduado`: el footer queda al final y el graduado tiene Perfil en la barra.
10. `aislamientoEntreUniversidades`: el Rector de otra universidad no ve estos títulos.

**OWASP ZAP:**
- El escaneo se hacía con una sola sesión (el antiguo Administrador). Ahora se hace una pasada por rol: Secretario y Administrador Local. Así cubre las pantallas de cada uno y genera dos reportes.
- Se excluye `/login` del escaneo activo, porque un inicio de sesión nuevo reemplazaba la sesión del escaneo.
- Se agregó `/perfil` a las URL que ZAP visita.

**GitLab CI:**
- **Cobertura JaCoCo** en el job `test`: GitLab muestra el porcentaje y marca las líneas cubiertas en los merge requests.
- **Job `zap` con un escaneo por rol**, y el sitio levantado sin límite de solicitudes (`SITIO_ARGS`), para que ZAP no reciba respuestas 429.
- **Job `metricas_iso25010`** actualizado a los cinco roles. Antes usaba «Administrador» y «Funcionario», que ya no existen.

**MockMvc (nuevas o reescritas):**
- `RolesYFlujoTest` (13);
- `CuentasYCompartirTest` (7);
- `CatalogosTest` (3): edición y eliminación de facultades, carreras y graduados, que no tenían pruebas;
- `AlcanceUniversidadTest` (16);
- vista previa de la carga masiva.

## 4. Cómo ejecutarlas

Todos los comandos se corren desde la carpeta `proyecto`, en PowerShell, con `JAVA_HOME` apuntando al JDK 21.

| Qué | Comando | Dónde queda el resultado |
|---|---|---|
| Pruebas MockMvc y cobertura | `.\mvnw.cmd test` | `target\surefire-reports\` y `target\site\jacoco\index.html` |
| Selenium (Chrome sin ventana) | `.\mvnw.cmd test -Pselenium` | `target\selenium\resultado_selenium.txt` y `capturas\` |
| Selenium viendo el navegador | `.\mvnw.cmd test -Pselenium "-Dselenium.visible=true"` | Igual |
| Medidor ISO 25010 | Con el sitio corriendo: `metricas\medir_metricas.bat http://localhost:8080` | `metricas\resultado_metricas.txt` |
| OWASP ZAP | Con el sitio corriendo **sobre una base de prueba** y Docker abierto: `powershell -ExecutionPolicy Bypass -File seguridad\zap\escanear_zap.ps1 -Puerto 8080` | `seguridad\zap\zap-reporte-secretario.html` y `zap-reporte-admin-local.html` |
| GitLab CI | Hacer commit y push a GitLab | GitLab → Build → Pipelines (cada job deja sus reportes como artifacts) |

Advertencias:
- **ZAP ensucia la base.** El escaneo activo envía datos de ataque a los formularios y deja registros basura. Se corre contra una base de prueba (en esta corrida, un MySQL temporal en Docker), nunca contra la del equipo.
- **El medidor sí limpia.** Crea sus propios datos, los borra al final y espera al minuto siguiente cuando se va a pasar del límite de solicitudes.

**Etapas del pipeline** (`.gitlab-ci.yml`):

```
build  → mvn package; comprueba que el .war trae las JSP
test   → mvn test con MySQL; reporte JUnit y cobertura JaCoCo
calidad→ selenium (Chrome)  |  metricas_iso25010 (contra el .war y MySQL)
security → zap (una pasada por rol; falla si hay riesgo Alto, sin bloquear el deploy)
deploy → solo en main
```

---

## 5. Métricas (ISO/IEC 25010, fórmulas de ISO/IEC 25023)

### 5.1 Adecuación funcional

| Métrica | Fórmula | Valor | Fuente |
|---|---|---|---|
| Completitud funcional | HU con todas sus pruebas OK / HU medidas | **18 / 18 = 100 %** | Medidor ISO 25010 |
| Corrección funcional | Pruebas funcionales OK / ejecutadas | **53 / 53 = 100 %** | Medidor ISO 25010 |
| Corrección en el navegador | Flujos Selenium OK / flujos | **19 / 20**; el que falta es una observación de usabilidad, no un fallo funcional | Selenium |
| Reglas del servidor | Pruebas OK / pruebas | **104 / 104 = 100 %** | MockMvc |
| Cobertura de requisitos del documento de roles | Requisitos con al menos una prueba / requisitos implementados | **17 / 17** (tabla de la sección 2) | Matriz de trazabilidad |

### 5.2 Seguridad

| Métrica | Fórmula | Valor | Fuente |
|---|---|---|---|
| Confidencialidad (control de acceso) | Accesos indebidos rechazados / intentos | **48 / 48 = 100 %** | Medidor (incluye 20 casos de la matriz de roles y 3 de aislamiento) |
| Integridad | Entradas maliciosas o inválidas rechazadas / probadas | **22 / 22 = 100 %** (antes 20 / 22: fallaban XSS y el error 500) | Medidor |
| Superficie de ataque | Pruebas de exposición superadas | **37 / 37**; 18 rutas, 4 públicas | Medidor |
| Autenticidad | PDF firmado reconocido como válido; PDF alterado rechazado | **2 / 2** | Medidor y Selenium |
| No repudio y trazabilidad | Operaciones auditadas con su autor / operaciones probadas | **5 / 5** (crear, devolver, firmar, anular, eliminar) | Medidor (HU-09-01) |
| Vulnerabilidades por riesgo (ZAP) | Alertas Alto / Medio / Bajo-Info | ZAP_TABLA | OWASP ZAP |

### 5.3 Usabilidad

| Métrica | Fórmula | Valor | Fuente |
|---|---|---|---|
| Tasa de éxito de tareas | Tareas completadas sin ayuda / tareas | **19 / 20** | Selenium |
| Pantallas con título e idioma | Pantallas con `<title>` y `lang` / revisadas | **8 / 8 = 100 %** | Selenium (usabilidad básica) |
| Campos sin etiqueta | Campos visibles sin `<label>` | **4 pantallas con 1 campo cada una** (el buscador de las tablas y el del login) | Selenium (observación) |
| Retroalimentación | Acciones que muestran mensaje de éxito o error / acciones | Títulos, Facultades y carreras, Usuarios, Universidades y Perfil con mensajes; antes Títulos no mostraba ninguno | Revisión y Selenium |
| Protección contra errores del usuario | Acciones destructivas con confirmación | Eliminar, anular, titular a todos e importar piden confirmación | Selenium (acepta los diálogos) |

### 5.4 Mantenibilidad

| Métrica | Fórmula | Valor | Fuente |
|---|---|---|---|
| Cobertura de líneas | Líneas ejecutadas por las pruebas / líneas | **89,4 %** (antes de agregar `CatalogosTest`: 83,1 %) | JaCoCo |
| Cobertura de ramas | Decisiones probadas / decisiones | **71,1 %** | JaCoCo |
| Cobertura de métodos | Métodos ejecutados / métodos | **89,1 %** | JaCoCo |
| Complejidad ciclomática | Suma por clase (61 clases) | **975** en total, unas 16 por clase. Las más complejas son `CargaMasivaService` (73), `TituloController` (50) y `AccesoInterceptor` (49), todas con más del 90 % de cobertura | JaCoCo |
| Relación de pruebas | Líneas de prueba / líneas de código Java | **3 032 / 4 612 = 0,66** | Conteo |
| Pruebas automatizadas | Pruebas que corren sin intervención | **124** (104 MockMvc y 20 Selenium), más 160 casos del medidor ISO 25010 | Ejecución de las suites |
| Modularidad | Reglas transversales en un solo lugar | Permisos (`AccesoInterceptor`), aislamiento (`AlcanceUniversidad`), roles (`Roles`), escape (`Escape`) y menú (`fragmentos/menu.jspf`) | Revisión |

### 5.5 Rendimiento (eficiencia de desempeño)

| Métrica | Fórmula | Valor | Fuente |
|---|---|---|---|
| Comportamiento temporal (servidor) | Operaciones con p95 dentro de la meta / operaciones | **14 / 14**. Lo más lento es `POST /login` con BCrypt (p95 73 ms, meta < 500 ms); verificar un PDF tarda 41 ms (meta < 2 s) y validar 200 filas, 26 ms (meta < 3 s) | Medidor |
| Tiempo de carga en el navegador | Pantallas con p95 < 2 s / pantallas | **14 / 14**; ninguna pasa de 90 ms | Selenium (Navigation Timing) |
| Tasa de errores | Respuestas 5xx / peticiones | **0 / 642 = 0 %** (antes 2 / 640 = 0,3 %) | Medidor |
| Capacidad ante abuso | El límite por IP se activa en el umbral exacto | La consulta 61 al portal y el intento 11 de login responden 429 | Medidor |

### 5.6 Defectos identificados y corregidos

| ID | Defecto | Cómo se detectó | Severidad | Estado | Prueba que lo verifica |
|---|---|---|---|---|---|
| V01 | XSS persistente y reflejado en Graduados, Universidades, Carreras, Usuarios y Títulos | ZAP y medidor | Alta | **Corregido**: `c:out` en celdas y opciones, y `esc:js` en los `onclick` | `escapeJavaScript`, medidor SEC-S08 y nuevo escaneo de ZAP |
| V02 | Un usuario de gestión podía dejar un título «Firmado» sin el Rector | Revisión y medidor | Alta | **Corregido**: el título siempre nace Pendiente y solo el Rector firma | `tituloNuevoQuedaPendiente`, medidor HU-FIRMA |
| V07a | Error 500 al borrar una universidad que tiene datos | Medidor | Media | **Corregido**: muestra un aviso y la conserva | `borrarUniversidadConDatos` |
| V07b | Error 500 al crear una carrera con una facultad inexistente | Medidor | Media | **Corregido**: se rechaza con 403 por alcance | Medidor HU-CAT |
| D1 | Al crear un Rector desde el formulario no se guardaba su universidad | Revisión | Media | **Corregido** | `adminLocalExigeUniversidad`, `facultadConRectorNuevo` |
| D2 | El Funcionario no tenía universidad y veía datos de todas | Requisito del equipo | Alta | **Corregido**: aislamiento por universidad | `AlcanceUniversidadTest` (16) |
| D3 | Asignación masiva: un `id` enviado en el formulario podía sobrescribir otra cuenta o universidad | Revisión | Alta | **Corregido**: el id se ignora al crear | `adminLocalCreaEnSuUniversidad` |
| D4 | La pantalla de Títulos no mostraba mensajes de éxito ni de error | Revisión visual | Baja | **Corregido** | Selenium `titularGraduadosSinTitulo` (lee el mensaje) |
| D5 | Menú con caracteres dañados («TÃ­tulos») | Captura de Selenium | Baja | **Corregido**: fragmento en ASCII | Revisión manual de 23 pantallas (busca «Ã») |
| D6 | El navegador usaba JS y CSS viejos guardados en caché | Prueba visual | Baja | **Corregido**: versión en los enlaces | Revisión visual |
| D7 | El footer no quedaba al final de la página | Pedido del equipo | Baja | **Corregido** | `footerYNavegacionDelGraduado` |
| D8 | Botones de cerrar sesión repetidos en 8 pantallas | Requisito | Baja | **Corregido** | `cerrarSesionSoloEnPerfil` |
| D9 | La contraseña la conocía el administrador sin obligar a cambiarla | Requisito | Media | **Corregido**: cambio obligatorio en el primer inicio | `contrasenaInicial`, `primerInicioYVerClave` |
| V03 | Formularios sin token anti-CSRF | ZAP | Media | **Abierto** | ZAP |
| V08 | Falta la cabecera Content-Security-Policy | ZAP | Media | **Abierto** | ZAP |
| V05 | Sin HTTPS obligatorio; cookie sin `Secure` | Revisión | Media | **Abierto** (depende del despliegue) | — |
| V10 | Sin análisis de dependencias (SCA) en el pipeline | Revisión | Media | **Abierto** | — |

**Indicadores:**
- **Defectos encontrados:** 17.
- **Corregidos:** 13 (**76 %**).
- **Abiertos:** 4. Los de severidad alta abiertos son **0**.
- **Defectos corregidos con una prueba automática que impide que vuelvan:** **11 de 13**. El del menú y el de caché se verificaron a mano.

---

## 6. Cómo ayudan estas métricas a mejorar el producto

- **Adecuación funcional:**
  - **Qué muestran:** si cada historia de usuario hace lo que promete.
  - **Cómo ayudan:** al estar automatizadas, un cambio que rompe un flujo (por ejemplo, el título que podía quedar «Firmado» sin el Rector) se detecta en minutos y no en la demo. La matriz de la sección 2 muestra qué requisito no tiene prueba antes de darlo por terminado.
- **Seguridad:**
  - **Qué muestran:** la confidencialidad y la integridad del medidor convierten la matriz de roles en un número que debe seguir en 100 %. ZAP encuentra lo que las pruebas no buscan.
  - **Cómo ayudan:** ZAP encontró el XSS; se corrigió y la métrica de integridad pasó de 90,9 % a 100 %. Repetir el escaneo en cada pipeline evita que la vulnerabilidad vuelva. La lista de defectos abiertos (CSRF, CSP, HTTPS, SCA) es el plan de trabajo del Capítulo 4.
- **Usabilidad:**
  - **Qué muestran:** las observaciones de Selenium señalan barreras concretas, como 4 campos sin etiqueta para lectores de pantalla.
  - **Cómo ayudan:** la tasa de éxito de tareas confirma que los cambios de roles no complicaron los flujos. Los mensajes de éxito o error que faltaban en Títulos salieron de esta revisión.
- **Mantenibilidad:**
  - **Qué muestran:** la cobertura indica dónde un cambio puede romper algo sin que nadie lo note. Así se encontraron Facultades, Carreras y Graduados entre 12 % y 52 %.
  - **Cómo ayudan:** con las pruebas nuevas subieron al 80–100 % y la cobertura total pasó de 83,1 % a 89,4 %. La complejidad indica qué clases conviene dividir o probar más (por ejemplo `CargaMasivaService`), y GitLab la muestra en cada merge request.
- **Rendimiento:**
  - **Qué muestran:** los tiempos p95 y la tasa de errores son una línea base.
  - **Cómo ayudan:** si una consulta nueva vuelve lenta una pantalla (por ejemplo, al crecer la tabla de títulos), el medidor lo marca contra la meta. La tasa de errores bajó de 0,3 % a 0 % al corregir los dos errores 500.
- **Defectos:**
  - **Qué muestran:** registrar cómo se detectó cada defecto muestra qué herramienta aporta más (ZAP y el medidor encontraron los de seguridad; la revisión visual, los de frontend).
  - **Cómo ayudan:** exigir una prueba por cada corrección evita que el defecto reaparezca. El porcentaje de corregidos y los abiertos por severidad sirven para decidir si una versión se puede entregar: hoy no hay defectos altos abiertos.

---

## 7. Pendiente

- **GitLab CI:** el pipeline no se ha ejecutado en GitLab porque falta hacer commit y push. La primera corrida puede requerir ajustes, por ejemplo la imagen `markhobson/maven-chrome` del job de Selenium.
- **Defectos abiertos:** quedan V03 (CSRF), V08 (CSP), V05 (HTTPS y cookie `Secure`) y V10 (análisis de dependencias, por ejemplo con OWASP Dependency-Check en el pipeline).
- **Usabilidad:** falta poner etiqueta a los 4 campos de búsqueda señalados por Selenium.
