# Despliegue en Railway (demo de un día)

Guía comprobada con la documentación oficial de Railway (docs.railway.com) el 2026-12-02 y con un ensayo local en Docker
(base MySQL vacía + `titulos.sql` + la imagen de este Dockerfile con 512 MB de memoria).

## Qué ya está hecho en el código

| Archivo | Cambio |
|---|---|
| `Dockerfile` | Multi-etapa: compila con `./mvnw -DskipTests package` en JDK 17 y ejecuta `java -jar app.war` en JRE 17. Copia `certificados/`. Memoria limitada con `JAVA_OPTS` (`-Xmx300m …`). |
| `.dockerignore` | Deja fuera `target/`, zips, docs, etc. |
| `application.properties` | `server.port=${PORT:8080}`; `server.forward-headers-strategy=native` (IP real del visitante y `https` detrás del proxy); puerto de la base en `DB_PORT` (por defecto 3306); `spring.jpa.show-sql=false`; `app.portal.url-publica=${APP_PORTAL_URL_PUBLICA:}`. |

En el ensayo local la app arrancó en el puerto que se le dio en `PORT`, con la firma digital activa, usando unos 260 MB de RAM,
y el inicio de sesión con las cuentas de prueba funcionó.

## Paso 0 – Subir el proyecto a GitHub (tú)

La carpeta `proyecto` no es un repositorio git. El `Dockerfile` tiene que quedar en la raíz del repositorio, así que sube
**la carpeta `proyecto`** como raíz. Crea en GitHub un repositorio **privado** vacío y, en PowerShell:

```powershell
cd C:\Users\willi\OneDrive\Desktop\Topicos\caso9_titulos\proyecto
git init
git add .
git commit -m "Despliegue en Railway"
git branch -M main
git remote add origin https://github.com/TU_USUARIO/TU_REPO.git
git push -u origin main
```

Contraseñas: la de la base de Railway nunca va al repositorio (va en variables). Ojo: `application.properties` ya trae como valor por
defecto la clave del certificado **de prueba** (`FIRMA_CLAVE`) y el `.p12` de prueba está en `certificados/`. Para la demo vale; con
un certificado real habría que quitar ese valor por defecto y ponerlo solo como variable.

## Paso 1 – Crear el proyecto en Railway (tú)

1. Entra en railway.com con tu cuenta de GitHub. Conectar GitHub verifica la cuenta y da la **Full Trial**
   (la Limited Trial restringe la red de salida).
2. Crea un proyecto nuevo desde el repositorio de GitHub (**New** → repositorio de GitHub). Si no aparece, instala la app de
   Railway en GitHub y dale acceso al repositorio: https://github.com/apps/railway-app/installations/new
3. Railway detecta el `Dockerfile` (en los logs de compilación sale `Using detected Dockerfile!`).
   **El primer despliegue fallará** porque aún no hay base de datos: es normal.

## Paso 2 – Añadir MySQL (tú)

En el lienzo del proyecto: botón **+ New** (o `Ctrl + K`) → **Database** → **MySQL**.
Deja el servicio con el nombre **`MySQL`**: las referencias de variables de abajo usan ese nombre.

## Paso 3 – Importar el SQL (tú, con el cliente mysql de tu contenedor local)

El panel de Railway muestra tablas y filas, pero la documentación no menciona importar un `.sql`. Se importa desde fuera:

1. Servicio **MySQL** → **Settings** → **Networking** → **Public Access**. Esto crea un proxy TCP y la variable
   `MYSQL_PUBLIC_URL` (pestaña **Variables** del servicio MySQL), con la forma
   `mysql://USUARIO:CONTRASEÑA@HOST:PUERTO/BASE`.
2. Con esos datos, usa el cliente `mysql` del contenedor `caso9-mysql` que ya tienes en Docker:

```powershell
docker cp database\titulos.sql caso9-mysql:/tmp/titulos.sql
```

```powershell
docker exec -e MYSQL_PWD=CONTRASEÑA caso9-mysql sh -c "mysql --default-character-set=utf8mb4 -h HOST -P PUERTO -u USUARIO BASE < /tmp/titulos.sql"
```

```powershell
docker exec -e MYSQL_PWD=CONTRASEÑA caso9-mysql mysql -h HOST -P PUERTO -u USUARIO BASE -e "SHOW TABLES"
```

   Deben salir 8 tablas: auditoria, carrera, facultad, graduado, titulo, titulo_pdf, universidad, usuario.
3. Cuando termines, quita **Public Access** (el tráfico de salida se cobra y la base queda expuesta). La app usa la red privada.

Qué scripts ejecutar:
- `database/titulos.sql`: **sí** (instalación nueva; ya trae roles y columnas nuevas).
- `database/migracion_roles.sql`: **no** (solo para una base creada con la versión antigua).
- `database/actualizar_claves_prueba.sql`: **no hace falta**; `titulos.sql` ya trae ese mismo hash para las cuentas de prueba.

Alternativa sin Docker: la CLI de Railway tiene `railway connect` (abre una consola de la base; necesita el cliente `mysql` instalado).

## Paso 4 – Variables del servicio de la app (tú)

Servicio de la app → pestaña **Variables** → **RAW Editor**, pega:

```
DB_HOST=${{MySQL.MYSQLHOST}}
DB_PORT=${{MySQL.MYSQLPORT}}
DB_NAME=${{MySQL.MYSQLDATABASE}}
DB_USER=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
```

Los cambios quedan "staged": pulsa **Deploy** en el aviso para aplicarlos.
El puerto 3306 ya no está fijo: `DB_PORT` toma el puerto real del servicio MySQL.
Opcional: `JAVA_OPTS` para cambiar el límite de memoria (por defecto `-Xmx300m -Xss512k -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC`).

## Paso 5 – Dominio público (tú)

Cuando el despliegue esté en verde: servicio de la app → **Settings** → **Networking** → **Public Networking** → **Generate Domain**.
Railway detecta el puerto donde escucha la app. Si pregunta, elige el que sale en los logs (`Tomcat started on port …`).

Después añade en **Variables** y pulsa **Deploy**:

```
APP_PORTAL_URL_PUBLICA=https://${{RAILWAY_PUBLIC_DOMAIN}}
```

(o pega la URL literal, p. ej. `https://xxxx.up.railway.app`, sin `/` al final).

**Importante:** el PDF de cada título se genera y se guarda la primera vez que se emite, con el QR de ese momento.
Configura `APP_PORTAL_URL_PUBLICA` **antes** de firmar títulos para la demo.

## Plan gratuito: consumo, sueño y paradas

- **Trial**: 5 USD una sola vez, durante 30 días, sin tarjeta. Al gastarse o pasar los 30 días, **los servicios se detienen**;
  los volúmenes (los datos de MySQL) se borran 30 días después de expirar.
- **Durante la Trial los servicios no se duermen** salvo que actives **Serverless** (servicio → **Settings** → **Deploy** →
  **Serverless**). Para la presentación, déjalo **desactivado**.
- **Plan Free** (después de la Trial): 1 USD al mes, servicios de hasta 1 vCPU y 0,5 GB de RAM, máximo 3 servicios.
  Los servicios **se duermen tras 5–10 minutos sin tráfico de salida** y despiertan con la siguiente petición (la base también).
  Esta app tarda unos 20 s en arrancar: la primera visita tras dormir será lenta. Si se acaba el dólar, se detienen hasta el mes siguiente.
- **Consumo**: railway.com/workspace/usage (página **Usage** de la configuración del workspace). Ahí también está
  **Set Usage Limits** para alertas o un límite duro (ojo: el límite duro apaga los servicios).
- Recomendación: haz la presentación dentro de la Trial, y revisa el consumo el día anterior.

## Redespliegues y cambios en la base

- Cada `git push` a `main` vuelve a desplegar la app automáticamente.
- Eso solo cambia el código: los cambios de tablas se ejecutan a mano como SQL (mismo método del paso 3).

## Si algo falla: dónde mirar

Haz clic en el despliegue: pestaña **Build Logs** (compilación) y los logs de despliegue (ejecución).
También: botón **Observability** arriba, o `railway logs` / `railway logs --build` con la CLI.

| Síntoma en los logs | Causa probable | Solución |
|---|---|---|
| `Access denied for user` o `Communications link failure` | Variables vacías o mal referenciadas (el servicio no se llama `MySQL`) | En **Variables**, revisa que los valores se resuelvan; ajusta el nombre en `${{…}}` |
| `Table 'xxx.usuario' doesn't exist` | El SQL no se importó en la base que usa `DB_NAME` | Repite el paso 3 con la base de `MYSQLDATABASE` |
| `Public Key Retrieval is not allowed` | Autenticación de MySQL 8 sin SSL | Pon `DB_NAME=${{MySQL.MYSQLDATABASE}}?allowPublicKeyRetrieval=true` |
| `Killed`, `OutOfMemoryError` o código 137 | Sin memoria | Baja `-Xmx` en `JAVA_OPTS` (p. ej. `-Xmx256m`) |
| "Application failed to respond" / 502 | El dominio apunta a otro puerto | Edita el puerto del dominio (icono de lápiz) al de `Tomcat started on port …` |
| El QR o el enlace lleva a otra dirección | `APP_PORTAL_URL_PUBLICA` vacía o mal | Corrígela y emite un título nuevo (los PDF ya guardados conservan su QR) |
| Falla la compilación en `mvnw` | Finales de línea o permisos | El Dockerfile ya lo corrige con `sed` y `chmod`; revisa que `.mvn/` esté en el repo |

## Lista de comprobación final

Cuentas de prueba (contraseña de `database/actualizar_claves_prueba.sql`): `prueba2@gmail.com` (Administrador General),
`local@gmail.com` (Administrador Local), `secretario@gmail.com` (Secretario), `prueba@gmail.com` (Rector), `graduado@gmail.com` (Graduado).

- [ ] Abrir `https://…up.railway.app` y entrar con `secretario@gmail.com`.
- [ ] Crear un graduado: se crea su cuenta automática `nombre.apellido@gmail.com` y aparece en la columna **Correo**.
- [ ] Crear un título para ese graduado.
- [ ] Entrar como rector (`prueba@gmail.com`) y firmarlo.
- [ ] Descargar el PDF del título.
- [ ] Escanear el QR o abrir el enlace de verificación desde el celular (con datos móviles, no la wifi de la sala): debe decir "Título válido".
- [ ] En el portal de verificación, probar **Ver título** y **Descargar PDF**.
- [ ] Entrar con la cuenta del graduado y usar **Ver título**.
- [ ] Revisar el consumo en railway.com/workspace/usage.
