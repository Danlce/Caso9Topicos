# Actualización de roles, responsabilidades y funcionalidades

Informe por etapas de los cambios pedidos en el documento «Actualización de roles, responsabilidades y funcionalidades». Los cambios se hicieron sobre el proyecto existente, sin reconstruirlo.

Decisiones del equipo antes de empezar:
- **Contraseñas:** al principio se implementó el envío por correo (SMTP). Después el equipo decidió retirarlo: el administrador vuelve a escribir la contraseña inicial al crear la cuenta, como antes.
- **«Nube»:** los PDF firmados se siguen guardando en MySQL (tabla `titulo_pdf`). No se agregó ningún servicio nuevo.
- **Roles:** Administrador pasa a Administrador General y Funcionario pasa a Secretario. Las cuentas existentes se migran con un script.
- **Administrador General:** sin acceso operativo a graduados ni títulos, como pide el documento.

---

## Etapa 1 – Análisis

**Ya existía, así que se adaptó sin duplicarlo:**
- aislamiento por universidad (`AlcanceUniversidad`);
- auditoría;
- carga masiva con validación y detección de duplicados;
- PDF con QR y firma PAdES, guardado en `titulo_pdf` con su huella SHA-256;
- verificación pública por código y por PDF;
- portal del graduado;
- contraseñas con BCrypt;
- protección contra la fijación de sesión;
- límite de solicitudes por IP.

**Faltaba:**
- los cinco roles;
- el flujo de devolución del Rector al Secretario;
- el cambio obligatorio de la contraseña inicial;
- el apartado Perfil y un cierre de sesión único;
- compartir títulos y descargar el PDF desde un enlace público;
- la auditoría filtrada por universidad;
- las estadísticas;
- la vista previa de la importación;
- el formato PDF/A.

**Conflicto encontrado:** cualquier usuario podía crear o editar un título en estado «Firmado» sin el Rector. Es la vulnerabilidad V02 del Capítulo 1 de seguridad y quedó corregida en la etapa 2.

## Etapa 2 – Roles y permisos

**Matriz de permisos.** Cada permiso se valida en el servidor y el menú solo muestra lo que el rol puede usar.

| Rol | Puede |
|---|---|
| Administrador General | Registrar universidades (junto con su primer Administrador Local), editarlas, activarlas o inactivarlas; gestionar cuentas de administración; ver estadísticas de la plataforma (sin información de títulos) y la auditoría general |
| Administrador Local | «Mi universidad»: ver los datos de su universidad y crear sus facultades y, en cada una, sus carreras; gestionar los usuarios de su universidad; consultar los títulos, las estadísticas (incluida la emisión de títulos) y la auditoría de su universidad |
| Secretario | Registrar e importar graduados; preparar títulos y ver su vista previa; corregir los devueltos; anular títulos |
| Rector | Revisar (vista previa), firmar o devolver con motivo los títulos de su universidad; descargar y verificar el PDF |
| Graduado | Consultar, descargar y compartir sus propios títulos |
| Todos | Perfil |

**Flujo de un título:**
1. El Secretario crea el título y queda «Pendiente». El servidor ignora cualquier otro estado que se envíe en el formulario.
2. El Rector lo firma y pasa a «Firmado», o lo devuelve con un motivo y pasa a «Devuelto».
3. El Secretario corrige un título devuelto y vuelve a quedar «Pendiente».
4. Un título firmado no se puede modificar, porque eso invalidaría la firma; solo se puede anular.

**Archivos:**
- **Nuevos:**
  - `seguridad/Roles.java`
  - `controller/EstadisticasController.java`
  - `views/estadisticas.jsp`
  - `views/fragmentos/menu.jspf` (un solo menú por rol, usado en todas las pantallas)
- **Modificados:**
  - `seguridad/AccesoInterceptor.java`: reescrito como matriz por ruta y rol; cualquier ruta que no esté en la lista se rechaza.
  - `seguridad/AlcanceUniversidad.java`
  - `controller/TituloController.java`, que suma la ruta `/titulos/devolver`
  - `controller/TituloDocumentoController.java`, que suma la ruta `/titulos/{id}/vista-previa`
  - `controller/UniversidadController.java`
  - `service/UniversidadService.java`
  - `controller/FacultadController.java`
  - `controller/CarreraController.java`
  - `controller/CargaMasivaController.java`
  - `carga/CargaMasivaService.java`
  - `carga/ResultadoCarga.java`
  - `auditoria/*`
  - las vistas `titulos.jsp`, `universidades.jsp`, `graduados.jsp`, `carga_masiva.jsp` y `home.jsp`
  - `js/carga_masiva.js`

**Carga masiva:**
- La hace el Secretario, solo para su universidad.
- Primero se valida el archivo y se muestra una vista previa; no se guarda nada hasta confirmar.
- Las carreras deben estar registradas en la universidad del Secretario.

**Auditoría:**
- Se registran: universidades, facultades, carreras, usuarios, importaciones, devoluciones, firmas, enlaces compartidos, descargas públicas y verificaciones públicas.
- Cada registro guarda su universidad, así que el Administrador Local solo ve las operaciones de la suya.

## Etapa 3 – Usuarios y Perfil

**Contraseñas iniciales** (sin correo, por decisión del equipo):
- El administrador escribe la contraseña inicial al crear la cuenta: mínimo 8 caracteres, con letras y números. Se guarda solo su hash BCrypt.
- Esa contraseña queda como temporal: en el primer inicio de sesión la cuenta solo puede usar Perfil hasta que el usuario elija la suya.
- Al editar una cuenta, el administrador puede poner una contraseña nueva, que también queda como temporal. Si deja el campo vacío, se conserva la actual.
- La contraseña nunca aparece en la auditoría ni en el log; solo se registra «Contraseña cambiada».

**Perfil**, disponible para los cinco roles:
- muestra los datos de la cuenta;
- permite cambiar la contraseña (pide la actual, la nueva y su confirmación; mínimo 8 caracteres con letras y números);
- es el único lugar con el botón de cerrar sesión. Se quitaron los otros 8 botones de cierre de sesión de las pantallas.

**Archivos:**
- **Nuevos:**
  - `controller/PerfilController.java`
  - `views/perfil.jsp`
- **Modificados:**
  - `seguridad/ContrasenaService.java` (reglas de contraseña)
  - `service/UsuarioService.java`
  - `service/UniversidadService.java`
  - `controller/UsuarioController.java`
  - `controller/UniversidadController.java`
  - `controller/paginaController.java`
  - `entity/Usuario.java`
  - `views/usuarios.jsp`
  - `views/universidades.jsp`
  - `js/usuarios.js`

## Etapa 4 – Títulos compartidos

- **Compartir título:** el botón está en el portal del graduado. El servidor comprueba que el título sea del graduado y esté firmado, y devuelve su enlace público. El enlace usa el código de verificación aleatorio, no el id interno.
- **Página del enlace:** es la misma página a la que lleva el QR del PDF. Cualquier persona puede verificar el título y descargar el PDF firmado sin iniciar sesión (ruta `/verificar/{codigo}/pdf`).
- **PDF de solo lectura:** se entrega el mismo archivo guardado al firmar, con la misma huella. No se modifica ni se guarda otra copia.
- **QR:** el destino del QR no cambió, porque ya apuntaba a esa página.

**Archivos:**
- `controller/GraduadoPortalController.java`
- `controller/PortalPublicoController.java`
- `views/mi_portal.jsp`
- `views/verificar.jsp`

## Etapa 5 – Verificación

- Se conservan la verificación por código, por QR y por subida del PDF, y ahora cada consulta queda en la auditoría.
- **PDF/A-2B:** el PDF del título se genera ahora con la fuente incrustada (LiberationSans, incluida en PDFBox), el perfil de color sRGB y metadatos XMP que declaran PDF/A-2B. El archivo es `portal/TituloPdfService.java`.

## Etapa 6 – Pruebas

| Suite | Resultado |
|---|---|
| `mvnw test` (MockMvc y H2) | **97 / 97** en verde |
| `mvnw test -Pselenium` (Chrome) | **13 / 13** en verde |
| Migración real en MySQL 8 | Se cargó el `titulos.sql` anterior, se aplicó `migracion_roles.sql` y las cuentas se convirtieron conservando sus vínculos |
| Prueba de humo en MySQL migrado | 26 pantallas de los 5 roles: HTTP 200, sin errores, sin botón de cerrar sesión fuera de Perfil |

**Pruebas nuevas:**
- `RolesYFlujoTest`: matriz de permisos, título nuevo siempre «Pendiente», devolución y corrección, vista previa, PDF/A, universidad con su Administrador Local, estadísticas y auditoría por universidad.
- `CuentasYCompartirTest`: contraseña inicial escrita por el administrador y cambio obligatorio, Perfil, cierre de sesión único y enlaces públicos.
- `AlcanceUniversidadTest`: reescrita para los cinco roles.
- `CargaMasivaControllerTest`: vista previa e importación limitada a la universidad del Secretario.
- Selenium: tres flujos nuevos (devolución con corrección, compartir título y Perfil con cierre de sesión).

## Ajustes posteriores (pedidos del equipo)

- **Ver la contraseña:** botón «Mostrar / Ocultar» en el inicio de sesión, en Perfil y en los formularios con contraseña (`js/ver_clave.js`).
- **Facultad con Rector nuevo:** si ningún rector existente corresponde, el selector de rector ofrece «+ Crear nuevo rector». La cuenta se crea en la universidad de la facultad, con la contraseña inicial que escribe el Administrador Local, en la misma transacción que la facultad.
- **Titular graduados sin título:** botón junto a «Agregar Título» (Secretario). Crea un título «Pendiente» de firma para cada graduado de su universidad que no tenga un título vigente de su carrera. Un título anulado no cuenta. No duplica: se vuelve a comprobar dentro de la transacción.
- **Frontend:**
  - el footer queda siempre al final de la página;
  - Perfil del graduado en la barra de navegación (antes era un botón suelto);
  - espacios entre títulos, tablas y leyendas en «Facultades y carreras»;
  - mensajes de éxito y error visibles en Títulos y en Facultades y carreras.
- Pruebas: 99 / 99 (MockMvc) y 13 / 13 (Selenium).

## Ajustes del perfil Administrador Local

- **«Mi universidad» unificada:** «Mi universidad» y «Facultades y carreras» pasan a ser una sola pantalla, «Mi universidad» (`/universidades`). Arriba muestra los datos de la universidad (nombre, tipo, estado, dirección, teléfono y correo) y sus totales. Debajo, cada facultad con su Rector y sus carreras; desde ahí se crean, editan y eliminan facultades, y en cada facultad sus carreras. Tiene un buscador de facultades y carreras.
- **Sin «Seleccionar universidad»:** el Administrador Local pertenece a una sola universidad, así que ya no la elige. La facultad queda siempre en la universidad de su cuenta (`FacultadController`). Si una solicitud trae otra universidad, el servidor responde 403, como antes. Al crear una carrera, la facultad ya viene dada por el bloque desde donde se abrió el formulario.
- **Rutas anteriores:** `/carreras` y `/facultades` (GET) solo redirigen a `/universidades`, para no romper marcadores. Las acciones de crear, editar y eliminar mantienen sus rutas y ahora vuelven a «Mi universidad», con mensaje de éxito.
- **Defecto corregido:** el formulario de editar facultad no enviaba la universidad y el servidor la pedía, así que editar una facultad desde la pantalla respondía 400. Ahora la facultad conserva su universidad.
- **Estadísticas del Administrador Local** (`/estadisticas`, vista `estadisticas_local.jsp`): solo datos de su universidad: emisión de títulos (total, por estado, vigentes, en proceso, anulados, por carrera y por año de emisión), facultades, carreras, graduados y usuarios por rol.
- **Estadísticas del Administrador General:** se quitó todo lo relacionado con títulos (bloque de títulos, columnas por estado y totales). Quedan universidades activas e inactivas, graduados, usuarios, facultades y carreras, en total y por universidad.
- **Menú del Administrador Local:** Home, Mi universidad, Usuarios, Títulos, Estadísticas y Auditoría.

**Archivos:**
- **Nuevos:** `views/mi_universidad.jsp`, `views/estadisticas_local.jsp`, `js/mi_universidad.js`, `css/mi_universidad.css`.
- **Eliminados:** `views/carreras.jsp`, `js/carreras.js` (reemplazados por «Mi universidad»).
- **Modificados:** `UniversidadController`, `FacultadController`, `CarreraController`, `EstadisticasController`, `AccesoInterceptor` (`/estadisticas` también para el Administrador Local), `views/estadisticas.jsp`, `views/universidades.jsp`, `fragmentos/menu.jspf`, `views/home.jsp`, `css/estadisticas.css`.
- **Pruebas actualizadas:** `AlcanceUniversidadTest` (tres pruebas nuevas), `RolesYFlujoTest`, `CatalogosTest`, `CalidadSeleniumTest`, `metricas/MedirMetricas.java` y `seguridad/zap/plan-zap.yaml`.

## Cambios en la base de datos

Para una base que ya existe:

```
mysql -u root -p titulos < database/migracion_roles.sql
```

Qué hace el script:
- **`usuario.rol`:** pasa a los cinco roles nuevos. Administrador se convierte en Administrador General y Funcionario en Secretario.
- **`usuario.debe_cambiar_clave`:** columna nueva.
- **Cuentas de Graduado:** toman la universidad de su registro de graduado.
- **`titulo.estado`:** suma el valor «Devuelto».
- **`titulo.motivo_devolucion`:** columna nueva.
- **`auditoria.id_universidad`:** columna nueva, con su índice.

`titulos.sql` ya trae todos estos cambios para las instalaciones nuevas, más dos cuentas de ejemplo en la universidad 3: `local@gmail.com` (Administrador Local) y `secretario@gmail.com` (Secretario). Ambas tienen la contraseña de prueba `1234556aA.` (cumple la política: 8+ caracteres con mayúscula, minúscula, número y carácter especial).

## Pendiente o fuera de alcance

- **Envío por correo:** se retiró a pedido del equipo. El documento pedía que el administrador no conociera la contraseña; ahora sí la conoce, pero el usuario debe cambiarla en su primer inicio de sesión.
- **PDF/A:** el archivo declara PDF/A-2B y cumple sus requisitos principales, pero no se validó con veraPDF. Para usar una sola fuente incrustada, la negrita y la cursiva ahora se simulan, así que el diseño del PDF cambió un poco.
- **Configuraciones globales del Administrador General:** no existe ese módulo y el documento no dice cuáles son, así que no se inventó.
- **Firma del Rector:** se conserva el mecanismo actual, en el que el Rector dibuja su firma en cada título. No se agregó una firma guardada en el perfil.
- **Privacidad del enlace:** el PDF público lleva el documento de identidad del graduado, igual que el título impreso. Cualquiera con el código o el QR puede descargarlo.
- **Hallazgos de seguridad del Capítulo 1 que siguen abiertos:**
  - faltan tokens CSRF (V03);
  - falta la cabecera CSP (V08);
  - en algunas vistas aún hay salidas sin escapar (V01). En títulos y usuarios ya se corrigieron.
