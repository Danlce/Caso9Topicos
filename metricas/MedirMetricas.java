import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

/**
 * Métricas de calidad del Caso 9 – Sistema Digital de Títulos Universitarios
 * (modelo ISO/IEC 25010, fórmulas de ISO/IEC 25023), medidas contra el sitio en ejecución:
 *
 *   Completitud funcional, Corrección funcional, Confidencialidad, Integridad,
 *   Superficie de ataque, Tasa de errores y Tiempo de respuesta.
 *
 * Uso (con el sitio levantado, desde la carpeta "proyecto"):
 *     java metricas\MedirMetricas.java
 *     java -Dbase=http://localhost:8099 metricas\MedirMetricas.java      (otro puerto)
 *
 * Necesita los usuarios de prueba de database/titulos.sql (clave 1234556aA.):
 *     prueba2@gmail.com (Administrador General) y prueba@gmail.com (Rector de otra universidad).
 * Recorre los cinco roles con datos propios: el Administrador General crea una universidad
 * con su Administrador Local; este crea la facultad (con un Rector nuevo), la carrera, un
 * Secretario y la cuenta de un graduado; el Secretario registra e importa graduados y prepara
 * los títulos; el Rector los revisa, devuelve o firma; el graduado los consulta y comparte.
 * Todo se elimina al final, así que se puede correr varias veces.
 * Respeta el límite de solicitudes del sitio (10 inicios de sesión y 60 consultas al portal
 * por minuto): cuando se va a pasar, espera al minuto siguiente. Tarda unos 4 a 6 minutos.
 * Deja el detalle en metricas/resultado_metricas.txt.
 */
public class MedirMetricas {

    static final String BASE = System.getProperty("base", "http://localhost:8080").replaceAll("/+$", "");
    static final Path SALIDA = Path.of(System.getProperty("salida", "metricas/resultado_metricas.txt"));
    static final String CLAVE = "1234556aA.";
    /** Contraseña inicial que escriben los administradores y la que elige cada cuenta en Perfil. */
    static final String CLAVE_INICIAL = "Metricas-2026";
    static final String CLAVE_NUEVA = "Metricas-Nueva-2026";
    static final String SUFIJO = String.valueOf(System.currentTimeMillis() % 1_000_000L);
    /** El mismo sufijo en letras: los nombres de personas solo admiten letras (carga masiva). */
    static final String LETRAS = SUFIJO.chars().mapToObj(c -> String.valueOf((char) ('a' + c - '0')))
            .reduce("", String::concat);

    static final String CF = "Correccion funcional";
    static final String CONF = "Confidencialidad";
    static final String INT = "Integridad";
    static final String SUP = "Superficie de ataque";

    static int peticiones = 0;
    static int erroresServidor = 0;
    static final List<String> DETALLE_5XX = new ArrayList<>();

    record Prueba(String metrica, String hu, String nombre, String esperado, String obtenido, boolean ok) {}

    static final List<Prueba> PRUEBAS = new ArrayList<>();
    static final List<String> AVISOS = new ArrayList<>();

    // =====================================================================  HTTP

    record Resp(int status, byte[] bytes, HttpHeaders headers, long us, String metodo, String ruta) {
        String body() { return new String(bytes, StandardCharsets.UTF_8); }
        String location() { return headers == null ? "" : headers.firstValue("location").orElse(""); }
        String tipo() { return headers == null ? "" : headers.firstValue("content-type").orElse(""); }
        String rutaRedireccion() {
            String l = location();
            if (l.startsWith("http")) {
                URI u = URI.create(l);
                return u.getRawPath() + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery());
            }
            return l;
        }
        boolean redirigeA(String ruta) {
            String r = rutaRedireccion().replaceAll(";jsessionid=[^?]*", "");
            return (status == 302 || status == 303) && (ruta.equals("/") ? r.equals("/") : r.startsWith(ruta));
        }
    }

    static synchronized void contar(Resp r) {
        peticiones++;
        if (r.status() >= 500 || r.status() < 0) {
            erroresServidor++;
            if (DETALLE_5XX.size() < 30) DETALLE_5XX.add(r.metodo() + " " + r.ruta() + " -> " + r.status());
        }
    }

    /** true mientras se prueba a propósito que el sitio responde 429. */
    static boolean probandoLimite = false;
    static long minutoActual = -1;
    static int loginsMinuto = 0, portalMinuto = 0;

    /** Antes de pasarse del límite del sitio, espera al minuto siguiente (salvo al probar el límite). */
    static synchronized void respetarLimite(String metodo, String ruta) {
        boolean login = "POST".equals(metodo) && ruta.equals("/login");
        boolean portal = ruta.startsWith("/verificar") || ruta.startsWith("/api/publico/");
        if (!login && !portal) return;
        long minuto = System.currentTimeMillis() / 60_000;
        if (minuto != minutoActual) {
            minutoActual = minuto;
            loginsMinuto = 0;
            portalMinuto = 0;
        }
        if (!probandoLimite && ((login && loginsMinuto >= 9) || (portal && portalMinuto >= 58))) {
            try {
                esperarNuevoMinuto(login ? "límite de 10 inicios de sesión por minuto" : "límite de 60 consultas por minuto al portal");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            minutoActual = System.currentTimeMillis() / 60_000;
            loginsMinuto = 0;
            portalMinuto = 0;
        }
        if (login) loginsMinuto++;
        if (portal) portalMinuto++;
    }

    static final class Cliente {
        final String nombre;
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient http;
        Resp ingreso;

        Cliente(String nombre) {
            this.nombre = nombre;
            this.http = HttpClient.newBuilder().cookieHandler(cookies)
                    .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();
        }

        String jsession() {
            return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID"))
                    .map(HttpCookie::getValue).findFirst().orElse(null);
        }

        Resp enviar(String metodo, String ruta, HttpRequest.Builder b) {
            respetarLimite(metodo, ruta);
            long t0 = System.nanoTime();
            Resp r;
            try {
                HttpResponse<byte[]> h = http.send(b.timeout(Duration.ofSeconds(60)).build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                r = new Resp(h.statusCode(), h.body(), h.headers(), (System.nanoTime() - t0) / 1_000, metodo, ruta);
            } catch (IOException | InterruptedException e) {
                r = new Resp(-1, e.toString().getBytes(StandardCharsets.UTF_8), null,
                        (System.nanoTime() - t0) / 1_000, metodo, ruta);
            }
            contar(r);
            return r;
        }

        HttpRequest.Builder req(String ruta) {
            return HttpRequest.newBuilder(URI.create(BASE + ruta));
        }

        Resp get(String ruta) { return enviar("GET", ruta, req(ruta).GET()); }

        Resp metodo(String m, String ruta) {
            return enviar(m, ruta, req(ruta).method(m, HttpRequest.BodyPublishers.noBody()));
        }

        Resp form(String ruta, String... claveValor) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i + 1 < claveValor.length; i += 2) {
                if (sb.length() > 0) sb.append('&');
                sb.append(enc(claveValor[i])).append('=').append(enc(claveValor[i + 1]));
            }
            return enviar("POST", ruta, req(ruta).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(sb.toString())));
        }

        /** Carga masiva: modo "validar" (vista previa, no guarda) o "importar". */
        Resp archivoModo(String ruta, String modo, String nombreArchivo, byte[] datos) {
            String limite = "----metricas" + System.nanoTime();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.writeBytes(("--" + limite + "\r\nContent-Disposition: form-data; name=\"modo\"\r\n\r\n" + modo + "\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.writeBytes(("--" + limite + "\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\"" + nombreArchivo
                    + "\"\r\nContent-Type: text/csv\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.writeBytes(datos);
            out.writeBytes(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return enviar("POST", ruta, req(ruta).header("Content-Type", "multipart/form-data; boundary=" + limite)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())));
        }

        Resp archivo(String ruta, String campo, String nombreArchivo, String mime, byte[] datos) {
            String limite = "----metricas" + System.nanoTime();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            String cabecera = "--" + limite + "\r\nContent-Disposition: form-data; name=\"" + campo
                    + "\"; filename=\"" + nombreArchivo + "\"\r\nContent-Type: " + mime + "\r\n\r\n";
            out.writeBytes(cabecera.getBytes(StandardCharsets.UTF_8));
            out.writeBytes(datos);
            out.writeBytes(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return enviar("POST", ruta, req(ruta).header("Content-Type", "multipart/form-data; boundary=" + limite)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())));
        }
    }

    static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    static Cliente entrar(String nombre, String correo, String clave) {
        Cliente c = new Cliente(nombre);
        c.get("/login");
        c.ingreso = c.form("/login", "correo", correo, "password", clave);
        return c;
    }

    // =====================================================================  registro de pruebas

    static void caso(String metrica, String hu, String nombre, String esperado, String obtenido, boolean ok) {
        PRUEBAS.add(new Prueba(metrica, hu, nombre, esperado, obtenido, ok));
        System.out.printf("%s %-9s %s%n", ok ? "OK   " : "FALLA", hu, nombre);
    }

    static void estado(String metrica, String hu, String nombre, int esperado, Resp r) {
        caso(metrica, hu, nombre, String.valueOf(esperado), String.valueOf(r.status()), r.status() == esperado);
    }

    static void redir(String metrica, String hu, String nombre, String destino, Resp r) {
        caso(metrica, hu, nombre, "302 -> " + destino, r.status() + (r.location().isEmpty() ? "" : " -> " + r.rutaRedireccion()),
                r.redirigeA(destino));
    }

    static void cond(String metrica, String hu, String nombre, String esperado, Resp r, boolean ok, String detalle) {
        caso(metrica, hu, nombre, esperado, r.status() + (detalle == null || detalle.isEmpty() ? "" : " + " + detalle), ok);
    }

    static void aviso(String s) {
        AVISOS.add(s);
        System.out.println("[aviso] " + s);
    }

    // =====================================================================  lectura de las páginas

    static final Pattern TD_ID = Pattern.compile("<td>\\s*(\\d+)\\s*</td>");
    /** En «Mi universidad» cada facultad es un bloque con su id en data-facultad (no una fila de tabla). */
    static final Pattern FACULTAD_ID = Pattern.compile("data-facultad=\"(\\d+)\"");
    static final Pattern OPTION_ID = Pattern.compile("<option value=\"(\\d+)\"");
    static final Pattern CODIGO = Pattern.compile("<td>\\s*([0-9A-Fa-f]{32})\\s*</td>");

    /**
     * El último id (según el patrón) que aparece antes de la marca en la página.
     * Se busca desde la tabla (tbody): el mensaje de éxito de arriba también puede nombrar el registro.
     */
    static Integer idAntes(String html, String marca, Pattern patron) {
        int tabla = html.indexOf("<tbody");
        if (tabla > 0) html = html.substring(tabla);
        int i = html.indexOf(marca);
        if (i < 0) return null;
        Matcher m = patron.matcher(html.substring(0, i));
        Integer id = null;
        while (m.find()) id = Integer.valueOf(m.group(1));
        return id;
    }

    /** Id del bloque de la facultad "nombre" en la pantalla Mi universidad (el nombre va en su título). */
    static Integer idFacultadEn(String html, String nombre) {
        int i = html.indexOf(" " + nombre + "</h3>");
        if (i < 0) return null;
        Matcher m = FACULTAD_ID.matcher(html.substring(0, i));
        Integer id = null;
        while (m.find()) id = Integer.valueOf(m.group(1));
        return id;
    }

    record Fila(int id, String codigo) {}

    /** El título más nuevo de la lista cuyo graduado es "nombre" y que no esté en "conocidos". */
    static Fila tituloNuevo(Cliente cliente, String nombreGraduado, Set<Integer> conocidos) {
        String html = cliente.get("/titulos").body();
        Fila mejor = null;
        for (String fila : html.split("<tr")) {
            if (!fila.contains("<td>" + nombreGraduado + "</td>") && !fila.contains("<td>" + escapar(nombreGraduado) + "</td>")) continue;
            Matcher mi = TD_ID.matcher(fila);
            Matcher mc = CODIGO.matcher(fila);
            if (mi.find() && mc.find()) {
                int id = Integer.parseInt(mi.group(1));
                if (!conocidos.contains(id) && (mejor == null || id > mejor.id())) mejor = new Fila(id, mc.group(1));
            }
        }
        if (mejor != null) conocidos.add(mejor.id());
        return mejor;
    }

    static String motivo(String json) {
        Matcher m = Pattern.compile("\"motivo\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : json.substring(0, Math.min(160, json.length()));
    }

    static String escapar(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&#034;").replace("'", "&#039;");
    }

    static String api(String codigo) {
        Resp r = new Cliente("anonimo").get("/api/publico/titulos/" + codigo);
        Matcher m = Pattern.compile("\"resultado\"\\s*:\\s*\"([A-Z_]+)\"").matcher(r.body());
        return m.find() ? m.group(1) : "status " + r.status();
    }

    static String resultadoPortal(Resp r) {
        Matcher m = Pattern.compile("class=\"v-resultado v-([A-Z_]+)\"").matcher(r.body());
        return m.find() ? m.group(1) : "sin resultado";
    }

    static String firmaPortal(Resp r) {
        Matcher m = Pattern.compile("class=\"v-firma v-firma-([A-Z_]+)\"").matcher(r.body());
        return m.find() ? m.group(1) : "sin firma";
    }

    static boolean contiene(byte[] datos, String texto) {
        return new String(datos, StandardCharsets.ISO_8859_1).contains(texto);
    }

    static boolean esPdf(Resp r) {
        return r.status() == 200 && r.bytes().length > 4 && contiene(java.util.Arrays.copyOf(r.bytes(), 5), "%PDF-");
    }

    static byte[] firmaPng() throws IOException {
        BufferedImage img = new BufferedImage(160, 50, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0, 51, 102));
        g.setStroke(new BasicStroke(3));
        g.drawLine(10, 35, 60, 12);
        g.drawLine(60, 12, 100, 38);
        g.drawLine(100, 38, 150, 15);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    static void esperarNuevoMinuto(String motivo) throws InterruptedException {
        long ahora = System.currentTimeMillis();
        long siguiente = (ahora / 60_000 + 1) * 60_000 + 500;
        System.out.printf("... esperando %d s al minuto siguiente (%s)%n", (siguiente - ahora) / 1000, motivo);
        Thread.sleep(siguiente - ahora);
    }

    // =====================================================================  datos que crea la corrida

    static Cliente general, local, secretario, rector, rectorOtra, graduado;
    static Integer idUniversidad, idFacultad, idCarrera, idRector, idSecretario, idLocal, idGraduadoCuenta;
    static final List<Integer> GRADUADOS = new ArrayList<>();
    static final Set<Integer> TITULOS = new LinkedHashSet<>();
    static final Set<Integer> TITULOS_ELIMINADOS = new HashSet<>();
    static String uniNombre, carreraNombre;
    static String nomA, nomB, nomC;
    static Fila tFirmar, tAnular, tEliminar, tDiego, tFirmaMala;
    static byte[] pdfFirmado;

    // =====================================================================  main

    public static void main(String[] args) throws Exception {
        System.out.println("Midiendo " + BASE + " ...");
        Resp inicio = new Cliente("anonimo").get("/");
        if (inicio.status() < 0) {
            System.out.println("No se pudo conectar con " + BASE + ". Levanta el sitio primero (mvnw spring-boot:run).");
            System.exit(1);
        }

        pruebasFuncionales();
        pruebasConfidencialidad();
        pruebasIntegridad();
        pruebasSuperficie();

        esperarNuevoMinuto("límite de 60 consultas por minuto al portal");
        Map<String, long[]> tiempos = medirTiempos();

        limpiar();

        esperarNuevoMinuto("prueba del límite de solicitudes");
        pruebasLimite(tiempos);

        imprimirReporte(tiempos);
    }

    // =====================================================================  corrección funcional

    static void pruebasFuncionales() throws Exception {
        // ---- Inicio de sesión: Administrador General y cuentas de ejemplo de titulos.sql
        general = entrar("general", "prueba2@gmail.com", CLAVE);
        redir(CF, "HU-LOGIN", "El Administrador General inicia sesión y entra al inicio", "/home", general.ingreso);
        rectorOtra = entrar("rector-otra", "prueba@gmail.com", CLAVE);
        redir(CF, "HU-LOGIN", "Un Rector inicia sesión", "/home", rectorOtra.ingreso);
        Cliente malo = entrar("malo", "prueba2@gmail.com", "clave-incorrecta");
        redir(CF, "HU-LOGIN", "Una contraseña incorrecta no entra", "/login?error", malo.ingreso);
        if (!general.ingreso.redirigeA("/home")) {
            throw new IllegalStateException("No se pudo iniciar sesión como Administrador General (prueba2@gmail.com / 1234556aA.). "
                    + "Revisa que la base tenga los datos de database/titulos.sql (o que se aplicó migracion_roles.sql).");
        }

        // ---- Administrador General: universidad con su primer Administrador Local
        uniNombre = "Universidad Metricas " + LETRAS;
        String correoLocal = "local" + SUFIJO + "@prueba.test";
        Resp r = general.form("/universidades", "nombre", uniNombre, "tipo", "Pública", "direccion", "Panama",
                "telefono", "600-0000", "correo", "metricas" + SUFIJO + "@prueba.test", "estado", "Activa",
                "adminNombre", "Local Metricas", "adminCorreo", correoLocal, "adminClave", CLAVE_INICIAL);
        idUniversidad = idAntes(general.get("/universidades").body(), "<td>" + uniNombre + "</td>", TD_ID);
        cond(CF, "HU-ROL", "El Administrador General registra una universidad con su Administrador Local",
                "302 + aparece en la lista", r, r.status() == 302 && idUniversidad != null, "id " + idUniversidad);
        idLocal = idAntes(general.get("/usuarios").body(), correoLocal, TD_ID);
        local = entrarConClaveInicial("local", correoLocal, "/home");

        // ---- Administrador Local: facultad con un Rector nuevo, carrera y usuarios
        String facNombre = "Facultad Metricas " + LETRAS;
        String correoRector = "rector" + SUFIJO + "@prueba.test";
        // Mi universidad: la facultad queda en la universidad del Administrador Local, sin elegirla
        r = local.form("/facultades", "nombre", facNombre,
                "idRector", "nuevo", "rectorNombre", "Rector Metricas", "rectorCorreo", correoRector,
                "rectorClave", CLAVE_INICIAL);
        String miUniversidad = local.get("/universidades").body();
        idFacultad = idFacultadEn(miUniversidad, facNombre);
        cond(CF, "HU-CAT", "El Administrador Local registra una facultad creando su Rector", "302 + aparece en la lista", r,
                r.status() == 302 && idFacultad != null, "id " + idFacultad);
        idRector = idAntes(local.get("/usuarios").body(), correoRector, TD_ID);
        rector = entrarConClaveInicial("rector", correoRector, "/home");

        carreraNombre = "Ingenieria de Metricas " + LETRAS;
        r = local.form("/carreras", "nombre", carreraNombre, "duracionAnos", "4", "grado", "Ingeniería",
                "modalidad", "Virtual", "estado", "Activa", "idFacultad", String.valueOf(idFacultad));
        idCarrera = idAntes(local.get("/universidades").body(), carreraNombre, TD_ID);
        cond(CF, "HU-CAT", "Se registra una carrera en la facultad", "302 + aparece en la lista", r,
                r.status() == 302 && idCarrera != null, "id " + idCarrera);

        String correoS = "secretario" + SUFIJO + "@prueba.test";
        r = local.form("/usuarios", "nombre", "Secretario Metricas", "correo", correoS, "password", CLAVE_INICIAL,
                "rol", "Secretario", "estado", "Activo");
        idSecretario = idAntes(local.get("/usuarios").body(), correoS, TD_ID);
        cond(CF, "HU-USR", "El Administrador Local crea un Secretario", "302 + aparece en la lista", r,
                r.status() == 302 && idSecretario != null, "id " + idSecretario);
        secretario = entrarConClaveInicial("secretario", correoS, "/home");

        // ---- Secretario: graduados (registro manual y carga masiva con vista previa)
        nomA = "Ana Metricas " + LETRAS;
        r = secretario.form("/graduados", "nombre", nomA, "documento", "MT-" + SUFIJO + "-1", "carrera", carreraNombre,
                "fecha_graduacion", "2025-12-15", "idUniversidad", String.valueOf(idUniversidad));
        String grads = secretario.get("/graduados").body();
        Integer gA = idAntes(grads, "<td>MT-" + SUFIJO + "-1</td>", TD_ID);
        if (gA != null) GRADUADOS.add(gA);
        cond(CF, "HU-GRAD", "El Secretario registra un graduado", "302 + aparece en la lista", r, r.status() == 302 && gA != null, "id " + gA);

        nomB = "Beto Metricas " + LETRAS;
        nomC = "Carla Metricas " + LETRAS;
        String csv = "documento,nombre,universidad,carrera,fecha_graduacion\n"
                + "MT-" + SUFIJO + "-2," + nomB + "," + uniNombre + "," + carreraNombre + ",2025-12-15\n"
                + "MT-" + SUFIJO + "-3," + nomC + "," + uniNombre + "," + carreraNombre + ",2025-12-15\n";
        byte[] csvBytes = csv.getBytes(StandardCharsets.UTF_8);
        r = secretario.archivoModo("/graduados/carga-masiva", "validar", "graduados.csv", csvBytes);
        boolean nadaGuardado = !secretario.get("/graduados").body().contains("MT-" + SUFIJO + "-2");
        cond(CF, "HU-EP07-01", "La vista previa valida el archivo sin guardar nada", "200 + simulacion + validas 2", r,
                r.status() == 200 && r.body().contains("\"simulacion\":true") && r.body().contains("\"validas\":2") && nadaGuardado,
                nadaGuardado ? "nada guardado" : "se guardó");
        r = secretario.archivoModo("/graduados/carga-masiva", "importar", "graduados.csv", csvBytes);
        grads = secretario.get("/graduados").body();
        Integer gB = idAntes(grads, "<td>MT-" + SUFIJO + "-2</td>", TD_ID);
        Integer gC = idAntes(grads, "<td>MT-" + SUFIJO + "-3</td>", TD_ID);
        if (gB != null) GRADUADOS.add(gB);
        if (gC != null) GRADUADOS.add(gC);
        cond(CF, "HU-EP07-01", "Al confirmar, la carga masiva inserta las filas válidas", "200 + insertadas 2", r,
                r.status() == 200 && r.body().contains("\"insertadas\":2") && gB != null && gC != null,
                r.body().contains("\"insertadas\":2") ? "insertadas 2" : motivo(r.body()));

        String csvMixto = "documento,nombre,universidad,carrera,fecha_graduacion\n"
                + "MT-" + SUFIJO + "-4,Dora Metricas " + LETRAS + "," + uniNombre + "," + carreraNombre + ",fecha-mala\n"
                + "MT-" + SUFIJO + "-5,Eva Metricas " + LETRAS + ",Universidad Que No Existe," + carreraNombre + ",2025-12-15\n";
        r = secretario.archivoModo("/graduados/carga-masiva", "importar", "mixto.csv", csvMixto.getBytes(StandardCharsets.UTF_8));
        grads = secretario.get("/graduados").body();
        boolean ningunaMala = !grads.contains("MT-" + SUFIJO + "-4") && !grads.contains("MT-" + SUFIJO + "-5");
        cond(CF, "HU-EP07-01", "Las filas con errores se rechazan y se informa el motivo", "insertadas 0, rechazadas 2", r,
                r.status() < 500 && r.body().contains("\"rechazadas\":2") && ningunaMala, ningunaMala ? "ninguna guardada" : "se guardó una fila mala");

        Resp plantilla = secretario.get("/graduados/carga-masiva/plantilla.csv");
        cond(CF, "HU-EP07-01", "Se descarga la plantilla CSV", "200 + encabezado", plantilla,
                plantilla.status() == 200 && plantilla.body().contains("documento,nombre,universidad"), "");

        // ---- Títulos: el Secretario prepara, el Rector revisa, firma o devuelve
        tFirmar = crearTitulo(nomA, gA, "Firmado"); // aunque se envíe "Firmado", queda Pendiente
        cond(CF, "HU-TIT", "El Secretario crea un título Pendiente con su código de verificación", "aparece con código de 32",
                secretario.get("/titulos"), tFirmar != null, tFirmar == null ? "no aparece" : "id " + tFirmar.id());
        tAnular = crearTitulo(nomB, gB, "Pendiente");
        tEliminar = crearTitulo(nomC, gC, "Pendiente");
        tFirmaMala = crearTitulo(nomA, gA, "Pendiente");

        if (tFirmar != null) {
            caso(CF, "HU-FIRMA", "Un título recién creado no es válido hasta que firma el Rector", "NO_VALIDO",
                    api(tFirmar.codigo()), "NO_VALIDO".equals(api(tFirmar.codigo())));
            Resp previa = rector.get("/titulos/" + tFirmar.id() + "/vista-previa");
            cond(CF, "HU-FIRMA", "El Rector revisa la vista previa (BORRADOR) antes de firmar", "200 application/pdf", previa,
                    esPdf(previa), previa.tipo());

            // ---- Devolución con motivo y corrección
            r = rector.form("/titulos/devolver", "idTitulo", String.valueOf(tFirmar.id()), "motivo", "Revisar la fecha de emisión");
            boolean devuelto = secretario.get("/titulos").body().contains("Revisar la fecha de emisi");
            cond(CF, "HU-FLUJO", "El Rector devuelve el título al Secretario con un motivo", "302 + Devuelto con motivo", r,
                    r.status() == 302 && devuelto, devuelto ? "si" : "no");
            r = secretario.form("/titulos/editar", "idTitulo", String.valueOf(tFirmar.id()), "idGraduado", String.valueOf(gA),
                    "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre,
                    "fecha_emision", "2026-11-30", "estado", "Pendiente");
            cond(CF, "HU-FLUJO", "El Secretario corrige y reenvía el título", "302", r, r.status() == 302, "");

            // ---- Firma del Rector + firma digital (HU-09-03)
            String imagen = "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
            r = rector.form("/titulos/firmar", "idTitulo", String.valueOf(tFirmar.id()), "firmaBase64", imagen);
            String est = api(tFirmar.codigo());
            cond(CF, "HU-FIRMA", "El Rector firma el título y queda válido", "302 + VALIDO", r,
                    r.status() == 302 && "VALIDO".equals(est), est);

            Resp pdf = secretario.get("/titulos/" + tFirmar.id() + "/pdf");
            pdfFirmado = esPdf(pdf) ? pdf.bytes() : null;
            cond(CF, "HU-S8-PDF", "Se descarga el PDF del título", "200 application/pdf", pdf, esPdf(pdf), pdf.tipo());
            boolean firmado = pdfFirmado != null && contiene(pdfFirmado, "/ByteRange") && contiene(pdfFirmado, "adbe.pkcs7.detached");
            cond(CF, "HU-09-03", "El PDF lleva firma digital PAdES (ByteRange, PKCS#7)", "firma incrustada", pdf, firmado,
                    firmado ? "si" : "no");
            boolean pdfa = pdfFirmado != null && contiene(pdfFirmado, "pdfaid:part");
            cond(CF, "HU-PDFA", "El PDF declara PDF/A (metadatos XMP)", "pdfaid", pdf, pdfa, pdfa ? "si" : "no");

            Resp ver = new Cliente("anonimo").get("/verificar/" + tFirmar.codigo());
            caso(CF, "HU-EP07-02", "El portal público verifica el título por código", "VALIDO", resultadoPortal(ver),
                    "VALIDO".equals(resultadoPortal(ver)));
            Resp qr = new Cliente("anonimo").get("/verificar/" + tFirmar.codigo() + "/qr.png");
            cond(CF, "HU-S8-QR", "El portal genera el QR del título", "200 image/png", qr,
                    qr.status() == 200 && qr.tipo().startsWith("image/png") && contiene(qr.bytes(), "PNG"), qr.tipo());
            if (pdfFirmado != null) {
                Resp vp = new Cliente("anonimo").archivo("/verificar/pdf", "archivo", "titulo.pdf", "application/pdf", pdfFirmado);
                caso(CF, "HU-S8-PDF", "Subir el PDF original al portal lo da por válido", "VALIDO",
                        resultadoPortal(vp), "VALIDO".equals(resultadoPortal(vp)));
                caso(CF, "HU-09-03", "El portal comprueba la firma digital del PDF", "VALIDA", firmaPortal(vp),
                        "VALIDA".equals(firmaPortal(vp)));
            }
        }
        Resp cer = new Cliente("anonimo").get("/verificar/certificado.cer");
        boolean cerOk = false;
        String cn = "";
        try {
            X509Certificate x = (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(cer.bytes()));
            cerOk = true;
            cn = x.getSubjectX500Principal().getName().replaceAll(",.*", "");
        } catch (Exception e) {
            cn = "no es un certificado";
        }
        cond(CF, "HU-09-03", "Se descarga el certificado público para verificar la firma", "200 + X.509", cer,
                cer.status() == 200 && cerOk, cn);

        Resp noExiste = new Cliente("anonimo").get("/verificar/" + "F".repeat(32));
        caso(CF, "HU-EP07-02", "Un código que no existe se informa como no encontrado", "NO_ENCONTRADO",
                resultadoPortal(noExiste), "NO_ENCONTRADO".equals(resultadoPortal(noExiste)));

        // ---- Modificar, anular y eliminar (Secretario)
        if (tAnular != null) {
            r = secretario.form("/titulos/editar", "idTitulo", String.valueOf(tAnular.id()), "idGraduado", String.valueOf(gB),
                    "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre + " (corregida)",
                    "fecha_emision", "2026-11-29", "estado", "Pendiente");
            boolean corregida = secretario.get("/titulos").body().contains(carreraNombre + " (corregida)");
            cond(CF, "HU-TIT", "Se modifica un título pendiente", "302 + cambio visible", r, r.status() == 302 && corregida, corregida ? "si" : "no");
            r = secretario.form("/titulos/editar", "idTitulo", String.valueOf(tAnular.id()), "idGraduado", String.valueOf(gB),
                    "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre + " (corregida)",
                    "fecha_emision", "2026-11-29", "estado", "Anulado");
            String est = api(tAnular.codigo());
            cond(CF, "HU-TIT", "Un título anulado deja de ser válido en el portal", "302 + NO_VALIDO", r,
                    r.status() == 302 && "NO_VALIDO".equals(est), est);
        }
        if (tEliminar != null) {
            r = secretario.form("/titulos/eliminar", "id", String.valueOf(tEliminar.id()));
            String est = api(tEliminar.codigo());
            if ("NO_ENCONTRADO".equals(est)) TITULOS_ELIMINADOS.add(tEliminar.id());
            cond(CF, "HU-TIT", "Se elimina un título y su código deja de existir", "302 + NO_ENCONTRADO", r,
                    r.status() == 302 && "NO_ENCONTRADO".equals(est), est);
        }

        // ---- Titulación masiva: Carla quedó sin título (se eliminó) y Beto solo tiene uno anulado
        r = secretario.form("/titulos/titular-todos");
        Fila masivoC = tituloNuevo(secretario, nomC, TITULOS);
        Fila masivoB = tituloNuevo(secretario, nomB, TITULOS);
        cond(CF, "HU-TIT", "Titular graduados sin título crea los que faltan", "302 + 2 títulos nuevos", r,
                r.status() == 302 && masivoC != null && masivoB != null, (masivoC != null ? 1 : 0) + (masivoB != null ? 1 : 0) + " nuevos");
        r = secretario.form("/titulos/titular-todos");
        Fila repetido = tituloNuevo(secretario, nomC, TITULOS);
        cond(CF, "HU-TIT", "Titular otra vez no duplica títulos", "302 + 0 nuevos", r, r.status() == 302 && repetido == null,
                repetido == null ? "0 nuevos" : "duplicó");

        // ---- HU-09-01 Auditoría (Administrador Local, solo su universidad)
        if (tFirmar != null) {
            Resp a = local.get("/auditoria?entidad=" + enc("Título") + "&idElemento=" + tFirmar.id());
            boolean ok = a.body().contains("au-CREAR") && a.body().contains("au-DEVOLVER") && a.body().contains("au-FIRMAR");
            cond(CF, "HU-09-01", "El historial del título muestra creación, devolución y firma", "CREAR, DEVOLVER y FIRMAR", a,
                    a.status() == 200 && ok, ok ? "si" : "no");
            boolean conUsuario = a.body().contains(correoRector) && a.body().contains(correoS);
            cond(CF, "HU-09-01", "Cada registro indica quién lo hizo", "correo del Secretario y del Rector", a, conUsuario,
                    conUsuario ? "si" : "no");
        }
        if (tAnular != null) {
            Resp a = local.get("/auditoria?entidad=" + enc("Título") + "&idElemento=" + tAnular.id());
            boolean ok = a.body().contains("au-MODIFICAR") && a.body().contains("au-ANULAR");
            cond(CF, "HU-09-01", "La modificación y la anulación quedan registradas por separado", "MODIFICAR y ANULAR", a,
                    ok, ok ? "si" : "no");
        }
        if (tEliminar != null) {
            Resp a = local.get("/auditoria?entidad=" + enc("Título") + "&idElemento=" + tEliminar.id());
            cond(CF, "HU-09-01", "La eliminación queda registrada aunque el título ya no exista", "ELIMINAR", a,
                    a.body().contains("au-ELIMINAR"), a.body().contains("au-ELIMINAR") ? "si" : "no");
        }
        Resp carga = local.get("/auditoria?accion=CARGA_MASIVA");
        cond(CF, "HU-09-01", "La carga masiva queda registrada", "CARGA_MASIVA", carga,
                carga.body().contains("au-CARGA_MASIVA"), carga.body().contains("au-CARGA_MASIVA") ? "si" : "no");

        // ---- HU-09-02 Portal del graduado: cuenta creada por el Administrador Local
        String correoG = "graduado" + SUFIJO + "@prueba.test";
        r = local.form("/usuarios", "nombre", nomA, "correo", correoG, "password", CLAVE_INICIAL,
                "rol", "Graduado", "estado", "Activo", "documentoGraduado", "MT-" + SUFIJO + "-1");
        idGraduadoCuenta = idAntes(local.get("/usuarios").body(), correoG, TD_ID);
        cond(CF, "HU-USR", "El Administrador Local crea la cuenta del graduado por su cédula", "302 + aparece en la lista", r,
                r.status() == 302 && idGraduadoCuenta != null, "id " + idGraduadoCuenta);
        graduado = entrarConClaveInicial("graduado", correoG, "/mi-portal");
        if (tFirmar != null) {
            Resp mp = graduado.get("/mi-portal");
            boolean suyo = mp.body().contains(tFirmar.codigo());
            boolean ajeno = masivoC != null && mp.body().contains(masivoC.codigo());
            cond(CF, "HU-09-02", "El graduado ve sus títulos con su estado", "200 + su título", mp,
                    mp.status() == 200 && suyo && mp.body().contains("Firmado"), suyo ? "si" : "no");
            cond(CF, "HU-09-02", "El graduado no ve títulos de otras personas", "sin títulos ajenos", mp, !ajeno, ajeno ? "ve uno ajeno" : "ninguno");
            Resp pd = graduado.get("/mi-portal/titulos/" + tFirmar.id() + "/pdf");
            cond(CF, "HU-09-02", "El graduado descarga el PDF de su título", "200 application/pdf", pd, esPdf(pd), pd.tipo());

            // ---- Compartir título: enlace público y PDF sin iniciar sesión
            Resp comp = graduado.form("/mi-portal/titulos/" + tFirmar.id() + "/compartir");
            boolean enlace = comp.status() == 200 && comp.body().contains("/verificar/" + tFirmar.codigo());
            cond(CF, "HU-COMPARTIR", "El graduado obtiene el enlace público de su título", "200 + enlace", comp, enlace,
                    enlace ? "si" : "no");
            Resp publico = new Cliente("anonimo").get("/verificar/" + tFirmar.codigo() + "/pdf");
            boolean mismo = esPdf(publico) && pdfFirmado != null && java.util.Arrays.equals(publico.bytes(), pdfFirmado);
            cond(CF, "HU-COMPARTIR", "Desde el enlace se descarga el mismo PDF firmado, sin sesión", "200 + mismo archivo",
                    publico, mismo, mismo ? "idéntico" : "distinto");
        }

        // ---- Perfil y cierre de sesión (solo desde Perfil, por POST)
        Resp perfil = secretario.get("/perfil");
        cond(CF, "HU-PERFIL", "El Perfil muestra la cuenta y el botón de cerrar sesión", "200 + correo + cerrar sesión", perfil,
                perfil.status() == 200 && perfil.body().contains(correoS) && perfil.body().contains("btnCerrarSesion"), "");
        Cliente temporal = entrar("temporal", "prueba2@gmail.com", CLAVE);
        Resp salir = temporal.form("/logout");
        Resp despues = temporal.get("/home");
        redir(CF, "HU-LOGIN", "Después de cerrar sesión ya no se entra al inicio", "/", despues);
        if (salir.status() >= 400) aviso("/logout respondió " + salir.status());
    }

    /**
     * Entra con la contraseña inicial que puso el administrador: el sitio lo manda a
     * Perfil, cambia la contraseña y comprueba que después llega a su pantalla.
     */
    static Cliente entrarConClaveInicial(String nombre, String correo, String destino) {
        Cliente c = entrar(nombre, correo, CLAVE_INICIAL);
        redir(CF, "HU-PERFIL", "La cuenta nueva (" + nombre + ") entra primero a Perfil a cambiar su contraseña", "/perfil", c.ingreso);
        Resp bloqueada = c.get(destino);
        Resp cambio = c.form("/perfil/clave", "actual", CLAVE_INICIAL, "nueva", CLAVE_NUEVA, "confirmacion", CLAVE_NUEVA);
        Resp luego = c.get(destino);
        cond(CF, "HU-PERFIL", "Tras cambiar la contraseña (" + nombre + ") ya usa su pantalla", "302 -> /perfil antes; 200 después",
                cambio, bloqueada.redirigeA("/perfil") && cambio.status() == 302 && luego.status() == 200,
                luego.status() == 200 ? "si" : "no");
        return c;
    }

    static Fila crearTitulo(String nombreGraduado, Integer idGraduado, String estado) {
        if (idGraduado == null) return null;
        secretario.form("/titulos", "idGraduado", String.valueOf(idGraduado), "idUniversidad", String.valueOf(idUniversidad),
                "carrera", carreraNombre, "fecha_emision", "2026-11-29", "estado", estado);
        Fila f = tituloNuevo(secretario, nombreGraduado, TITULOS);
        if (f == null) aviso("No se pudo crear el título de " + nombreGraduado);
        return f;
    }

    // =====================================================================  confidencialidad

    static void pruebasConfidencialidad() {
        Cliente anon = new Cliente("anonimo");
        String pdfAjeno = tFirmar == null ? "/titulos/1/pdf" : "/titulos/" + tFirmar.id() + "/pdf";
        for (String ruta : List.of("/home", "/titulos", "/graduados", "/usuarios", "/universidades", "/carreras",
                "/auditoria", "/estadisticas", "/perfil", "/mi-portal", "/graduados/carga-masiva", pdfAjeno)) {
            redir(CONF, "SEC-S08", "Sin sesión no se abre " + ruta, "/", anon.get(ruta));
        }
        estado(CONF, "SEC-S08", "Sin sesión no se crea un título", 401, anon.form("/titulos", "idGraduado", "1"));
        estado(CONF, "SEC-S08", "Sin sesión no se firma", 401, anon.form("/titulos/firmar", "idTitulo", "1", "firmaBase64", "x"));
        estado(CONF, "SEC-S08", "Sin sesión no se crean usuarios", 401, anon.form("/usuarios", "nombre", "x"));
        estado(CONF, "SEC-S08", "Sin sesión no se hace carga masiva", 401,
                anon.archivo("/graduados/carga-masiva", "archivo", "a.csv", "text/csv", "x".getBytes()));

        String idT = tAnular == null ? "1" : String.valueOf(tAnular.id());
        // Matriz de roles
        estado(CONF, "HU-ROL", "El Administrador General no entra a los títulos de las universidades", 403, general.get("/titulos"));
        estado(CONF, "HU-ROL", "El Administrador General no entra a los graduados", 403, general.get("/graduados"));
        estado(CONF, "HU-ROL", "El Administrador Local no crea títulos", 403, local.form("/titulos", "idGraduado", "1"));
        estado(CONF, "HU-ROL", "El Administrador Local no hace cargas masivas", 403,
                local.archivo("/graduados/carga-masiva", "archivo", "a.csv", "text/csv", "x".getBytes()));
        estado(CONF, "HU-ROL", "El Administrador Local no firma", 403,
                local.form("/titulos/firmar", "idTitulo", idT, "firmaBase64", "data:image/png;base64,AAAA"));
        estado(CONF, "HU-ROL", "El Administrador Local ve las estadísticas de su universidad", 200, local.get("/estadisticas"));
        estado(CONF, "HU-ROL", "El Rector no crea títulos", 403, rector.form("/titulos", "idGraduado", "1"));
        estado(CONF, "HU-ROL", "El Rector no elimina títulos", 403, rector.form("/titulos/eliminar", "id", idT));
        estado(CONF, "HU-ROL", "El Rector no crea usuarios", 403, rector.form("/usuarios", "nombre", "x", "rol", "Secretario"));
        estado(CONF, "HU-ROL", "El Rector no consulta la auditoría", 403, rector.get("/auditoria"));
        estado(CONF, "HU-ROL", "El Secretario no firma títulos", 403,
                secretario.form("/titulos/firmar", "idTitulo", idT, "firmaBase64", "data:image/png;base64,AAAA"));
        estado(CONF, "HU-ROL", "El Secretario no se da otro rol", 403,
                secretario.form("/usuarios/editar", "idUsuario", String.valueOf(idSecretario), "nombre", "x",
                        "correo", "x@x.test", "rol", "Administrador Local", "estado", "Activo"));
        estado(CONF, "HU-ROL", "El Secretario no elimina usuarios", 403, secretario.get("/usuarios/eliminar?id=1"));
        estado(CONF, "HU-ROL", "El Secretario no consulta la auditoría", 403, secretario.get("/auditoria"));
        estado(CONF, "HU-ROL", "Solo el Administrador General crea universidades", 403,
                local.form("/universidades", "nombre", "Intrusa", "tipo", "Privada", "estado", "Activa"));
        estado(CONF, "HU-09-01", "Nadie puede borrar registros de auditoría", 405, local.form("/auditoria", "id", "1"));

        // Aislamiento entre universidades: el Rector de otra universidad no ve ni firma estos títulos
        if (tFirmaMala != null) {
            String imagen = "data:image/png;base64,AAAA";
            try {
                imagen = "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
            } catch (IOException ignorada) {
                // se usa la imagen corta
            }
            rectorOtra.form("/titulos/firmar", "idTitulo", String.valueOf(tFirmaMala.id()), "firmaBase64", imagen);
            String est = api(tFirmaMala.codigo());
            caso(CONF, "HU-AISLAM", "El Rector de otra universidad no firma estos títulos", "NO_VALIDO", est, "NO_VALIDO".equals(est));
            boolean loVe = rectorOtra.get("/titulos").body().contains(tFirmaMala.codigo());
            caso(CONF, "HU-AISLAM", "El Rector de otra universidad no ve estos títulos", "no aparece",
                    loVe ? "aparece" : "no aparece", !loVe);
            estado(CONF, "HU-AISLAM", "El PDF de un título de otra universidad no se entrega", 404,
                    rectorOtra.get("/titulos/" + (tFirmar == null ? tFirmaMala.id() : tFirmar.id()) + "/pdf"));
        }

        redir(CONF, "HU-09-02", "El Graduado no entra a la gestión de títulos", "/mi-portal", graduado.get("/titulos"));
        redir(CONF, "HU-09-02", "El Graduado no entra a la auditoría", "/mi-portal", graduado.get("/auditoria"));
        redir(CONF, "HU-09-02", "El Graduado no descarga PDFs por la ruta de gestión", "/mi-portal", graduado.get(pdfAjeno));
        if (tAnular != null) {
            estado(CONF, "HU-09-02", "El Graduado no descarga el PDF de otra persona", 404,
                    graduado.get("/mi-portal/titulos/" + tAnular.id() + "/pdf"));
        }
        estado(CONF, "HU-09-02", "El Graduado no firma", 403,
                graduado.form("/titulos/firmar", "idTitulo", idT, "firmaBase64", "data:image/png;base64,AAAA"));
        estado(CONF, "HU-09-02", "El Graduado no modifica títulos", 403,
                graduado.form("/titulos/editar", "idTitulo", idT, "estado", "Firmado"));
        redir(CONF, "HU-09-02", "Los demás roles no usan el portal del graduado", "/home", secretario.get("/mi-portal"));

        // Sesión
        Cliente fij = new Cliente("fijacion");
        fij.get("/login");
        String antes = fij.jsession();
        fij.ingreso = fij.form("/login", "correo", "prueba2@gmail.com", "password", CLAVE);
        String despues = fij.jsession();
        caso(CONF, "SEC-S08", "Al iniciar sesión cambia el identificador de sesión (sin fijación)",
                "JSESSIONID distinto", antes == null ? "no había sesión previa" : (antes.equals(despues) ? "igual" : "distinto"),
                despues != null && !despues.equals(antes));
        String setCookie = fij.ingreso.headers() == null ? "" : String.join(" ", fij.ingreso.headers().allValues("set-cookie"));
        caso(CONF, "SEC-S08", "La cookie de sesión es HttpOnly", "HttpOnly",
                setCookie.isEmpty() ? "sin Set-Cookie" : (setCookie.contains("HttpOnly") ? "HttpOnly" : "sin HttpOnly"),
                setCookie.contains("HttpOnly"));
        fij.form("/logout");
        Cliente robada = new Cliente("robada");
        robada.cookies.getCookieStore().add(URI.create(BASE), cookie(despues));
        redir(CONF, "SEC-S08", "Una sesión cerrada no se puede reutilizar", "/", robada.get("/home"));

        Resp usuarios = local.get("/usuarios");
        boolean hash = Pattern.compile("\\$2[aby]\\$\\d\\d\\$").matcher(usuarios.body()).find();
        boolean clave = usuarios.body().contains(CLAVE_NUEVA) || usuarios.body().contains(CLAVE_INICIAL);
        cond(CONF, "SEC-S08", "La lista de usuarios no muestra contraseñas ni hashes", "sin contraseñas ni hash BCrypt", usuarios,
                !hash && !clave, hash || clave ? "las muestra" : "no");
        Resp cer = new Cliente("anonimo").get("/verificar/certificado.cer");
        cond(CONF, "HU-09-03", "El certificado público no incluye la clave privada", "sin PRIVATE KEY", cer,
                !contiene(cer.bytes(), "PRIVATE KEY"), "");
        if (tFirmar != null) {
            Resp j = new Cliente("anonimo").get("/api/publico/titulos/" + tFirmar.codigo());
            boolean documento = j.body().contains("MT-" + SUFIJO + "-1");
            cond(CONF, "SEC-S08", "La API pública no expone el documento de identidad", "sin documento", j, !documento,
                    documento ? "lo expone" : "no");
        }
    }

    static HttpCookie cookie(String valor) {
        HttpCookie c = new HttpCookie("JSESSIONID", valor == null ? "x" : valor);
        c.setPath("/");
        c.setVersion(0);
        return c;
    }

    // =====================================================================  integridad

    static void pruebasIntegridad() throws Exception {
        Cliente anon = new Cliente("anonimo");
        Resp sqli = anon.get("/verificar/" + enc("' OR '1'='1"));
        cond(INT, "SEC-S08", "Inyección SQL en el código de verificación no da un título válido", "<500 y no VALIDO", sqli,
                sqli.status() < 500 && !"VALIDO".equals(resultadoPortal(sqli)), resultadoPortal(sqli));
        Resp sqliApi = anon.get("/api/publico/titulos/" + enc("x' UNION SELECT 1 --"));
        cond(INT, "SEC-S08", "Inyección SQL en la API pública", "<500 y no VALIDO", sqliApi,
                sqliApi.status() < 500 && !sqliApi.body().contains("\"VALIDO\""), "");
        Cliente sqlLogin = entrar("sqli", "' OR '1'='1' -- ", "x");
        redir(INT, "SEC-S08", "Inyección SQL en el inicio de sesión no entra", "/login?error", sqlLogin.ingreso);
        Resp largo = anon.get("/verificar/" + "A".repeat(600));
        cond(INT, "SEC-S08", "Un código de 600 caracteres no rompe el portal", "<500 y no VALIDO", largo,
                largo.status() > 0 && largo.status() < 500 && !"VALIDO".equals(resultadoPortal(largo)), "");

        // XSS almacenado
        String xss = "<script>alert('xss" + SUFIJO + "')</script>";
        secretario.form("/graduados", "nombre", xss, "documento", "MT-" + SUFIJO + "-X", "carrera", carreraNombre,
                "fecha_graduacion", "2025-12-15", "idUniversidad", String.valueOf(idUniversidad));
        String grads = secretario.get("/graduados").body();
        Integer gX = idAntes(grads, "<td>MT-" + SUFIJO + "-X</td>", TD_ID);
        if (gX != null) GRADUADOS.add(gX);
        boolean crudo = grads.contains(xss);
        caso(INT, "SEC-S08", "Un nombre con <script> se muestra como texto en /graduados (sin XSS)", "escapado",
                crudo ? "se inyecta el script" : "escapado", !crudo);
        if (gX != null) crearTitulo(xss, gX, "Pendiente");
        crudo = secretario.get("/titulos").body().contains(xss);
        caso(INT, "SEC-S08", "El mismo nombre en /titulos se muestra como texto (sin XSS)", "escapado",
                crudo ? "se inyecta el script" : "escapado", !crudo);

        // PDF alterado
        if (pdfFirmado != null) {
            byte[] alterado = pdfFirmado.clone();
            int pos = new String(alterado, StandardCharsets.ISO_8859_1).indexOf("stream") + 20;
            alterado[pos] = (byte) (alterado[pos] ^ 0x01);
            Resp va = anon.archivo("/verificar/pdf", "archivo", "titulo.pdf", "application/pdf", alterado);
            caso(INT, "HU-09-03", "Un PDF con un byte cambiado no pasa como válido", "no VALIDO, firma no VALIDA",
                    resultadoPortal(va) + " / firma " + firmaPortal(va),
                    !"VALIDO".equals(resultadoPortal(va)) && !"VALIDA".equals(firmaPortal(va)));

            byte[] agregado = concat(pdfFirmado, "\n% contenido agregado despues de firmar\n%%EOF\n".getBytes(StandardCharsets.ISO_8859_1));
            Resp vg = anon.archivo("/verificar/pdf", "archivo", "titulo.pdf", "application/pdf", agregado);
            caso(INT, "HU-09-03", "Un PDF con contenido agregado después de firmar no pasa como válido", "no VALIDO",
                    resultadoPortal(vg) + " / firma " + firmaPortal(vg), !"VALIDO".equals(resultadoPortal(vg)));
        }
        Resp texto = anon.archivo("/verificar/pdf", "archivo", "titulo.pdf", "application/pdf", "esto no es un pdf".getBytes());
        cond(INT, "HU-S8-PDF", "Un archivo que no es PDF se rechaza sin error del servidor", "<500 y no VALIDO", texto,
                texto.status() > 0 && texto.status() < 500 && !"VALIDO".equals(resultadoPortal(texto)), resultadoPortal(texto));

        // Firma con datos que no son PNG
        if (tFirmaMala != null) {
            Resp f1 = rector.form("/titulos/firmar", "idTitulo", String.valueOf(tFirmaMala.id()),
                    "firmaBase64", "data:image/png;base64," + Base64.getEncoder().encodeToString("<?php echo 1; ?>".getBytes()));
            Resp f2 = rector.form("/titulos/firmar", "idTitulo", String.valueOf(tFirmaMala.id()), "firmaBase64", "javascript:alert(1)");
            String est = api(tFirmaMala.codigo());
            caso(INT, "HU-FIRMA", "Una firma que no es PNG se rechaza y el título sigue Pendiente", "NO_VALIDO",
                    f1.status() + "/" + f2.status() + " " + est, f1.status() < 500 && f2.status() < 500 && "NO_VALIDO".equals(est));
        }

        // Datos inválidos
        Resp sinGrad = secretario.form("/titulos", "idGraduado", "999999", "idUniversidad", String.valueOf(idUniversidad),
                "carrera", carreraNombre, "fecha_emision", "2026-11-29", "estado", "Pendiente");
        cond(INT, "HU-TIT", "Un título con un graduado que no existe se rechaza sin error del servidor", "<500", sinGrad,
                sinGrad.status() > 0 && sinGrad.status() < 500, "");
        Resp estadoRaro = secretario.form("/titulos", "idGraduado", String.valueOf(GRADUADOS.isEmpty() ? 1 : GRADUADOS.get(0)),
                "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre, "fecha_emision", "2026-11-29",
                "estado", "Firmado'; DROP TABLE titulo; --");
        Fila raro = tituloNuevo(secretario, nomA, TITULOS);
        String estRaro = raro == null ? "no se creó" : api(raro.codigo());
        cond(INT, "HU-TIT", "Un estado inventado se ignora: el título queda Pendiente (no válido)", "<500 y no VALIDO", estadoRaro,
                estadoRaro.status() < 500 && !"VALIDO".equals(estRaro), estRaro);
        Resp fechaMala = secretario.form("/titulos", "idGraduado", String.valueOf(GRADUADOS.isEmpty() ? 1 : GRADUADOS.get(0)),
                "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre, "fecha_emision", "no-es-fecha",
                "estado", "Pendiente");
        Fila conFechaMala = tituloNuevo(secretario, nomA, TITULOS);
        cond(INT, "HU-TIT", "Una fecha inválida no se guarda", "<500 y sin título nuevo", fechaMala,
                fechaMala.status() < 500 && conFechaMala == null, conFechaMala == null ? "no se guardó" : "se guardó");

        // Un título no puede nacer "Firmado" sin la firma del Rector
        if (secretario != null && !GRADUADOS.isEmpty()) {
            Resp sinRector = secretario.form("/titulos", "idGraduado", String.valueOf(GRADUADOS.get(0)),
                    "idUniversidad", String.valueOf(idUniversidad), "carrera", carreraNombre, "fecha_emision", "2026-11-29",
                    "estado", "Firmado");
            Fila directo = tituloNuevo(secretario, nomA, TITULOS);
            String est = directo == null ? "no se creó" : api(directo.codigo());
            cond(INT, "HU-FIRMA", "El Secretario no puede crear un título ya Firmado (sin el Rector)", "no VALIDO en el portal",
                    sinRector, directo == null || !"VALIDO".equals(est), est);
            if (tFirmaMala != null) {
                Resp ed = secretario.form("/titulos/editar", "idTitulo", String.valueOf(tFirmaMala.id()),
                        "idGraduado", String.valueOf(GRADUADOS.get(0)), "idUniversidad", String.valueOf(idUniversidad),
                        "carrera", carreraNombre, "fecha_emision", "2026-11-29", "estado", "Firmado");
                String est2 = api(tFirmaMala.codigo());
                cond(INT, "HU-FIRMA", "El Secretario no puede pasar un título a Firmado editándolo", "no VALIDO en el portal",
                        ed, !"VALIDO".equals(est2), est2);
            }
        }
        Resp carreraMala = local.form("/carreras", "nombre", "Carrera sin facultad", "duracionAnos", "4", "grado", "Ingeniería",
                "modalidad", "Virtual", "estado", "Activa", "idFacultad", "999999");
        cond(INT, "HU-CAT", "Una carrera con una facultad que no existe se rechaza sin error del servidor", "<500",
                carreraMala, carreraMala.status() > 0 && carreraMala.status() < 500, "");
        if (idUniversidad != null) {
            Resp borrarUsada = general.get("/universidades/eliminar?id=" + idUniversidad);
            boolean sigue = general.get("/universidades").body().contains("<td>" + uniNombre + "</td>");
            cond(INT, "HU-CAT", "Borrar una universidad que tiene facultades se impide sin error del servidor",
                    "<500 y la universidad sigue", borrarUsada, borrarUsada.status() > 0 && borrarUsada.status() < 500 && sigue,
                    sigue ? "sigue" : "se borró");
            if (!sigue) idUniversidad = null;
        }

        Resp malEncabezado = secretario.archivo("/graduados/carga-masiva", "archivo", "x.csv", "text/csv",
                "columna1,columna2\na,b\n".getBytes());
        estado(INT, "HU-EP07-01", "Un CSV con otro encabezado se rechaza completo", 400, malEncabezado);
        Resp exe = secretario.archivo("/graduados/carga-masiva", "archivo", "programa.exe", "application/octet-stream",
                new byte[] {'M', 'Z', 0, 0, 1, 2, 3});
        estado(INT, "HU-EP07-01", "Un archivo que no es CSV ni Excel se rechaza", 400, exe);
        String csvXss = "documento,nombre,universidad,carrera,fecha_graduacion\n"
                + "MT-" + SUFIJO + "-6,=HYPERLINK(\"http://malo\"),Universidad X,Carrera X,2025-12-15\n";
        Resp formula = secretario.archivo("/graduados/carga-masiva", "archivo", "formula.csv", "text/csv", csvXss.getBytes());
        boolean guardo = secretario.get("/graduados").body().contains("MT-" + SUFIJO + "-6");
        cond(INT, "HU-EP07-01", "Una fila inválida (fórmula, universidad inexistente) no se guarda", "<500 y no guardada",
                formula, formula.status() < 500 && !guardo, guardo ? "se guardó" : "no se guardó");
    }

    static byte[] concat(byte[] a, byte[] b) {
        byte[] r = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    // =====================================================================  superficie de ataque

    /** Rutas que expone el sitio y si deberían abrir sin sesión. */
    static final Map<String, Boolean> RUTAS = new LinkedHashMap<>();
    static {
        RUTAS.put("/", true);
        RUTAS.put("/login", true);
        RUTAS.put("/verificar", true);
        RUTAS.put("/verificar/certificado.cer", true);
        RUTAS.put("/home", false);
        RUTAS.put("/titulos", false);
        RUTAS.put("/graduados", false);
        RUTAS.put("/graduados/carga-masiva", false);
        RUTAS.put("/graduados/carga-masiva/plantilla.csv", false);
        RUTAS.put("/graduados/carga-masiva/plantilla.xlsx", false);
        RUTAS.put("/universidades", false);
        RUTAS.put("/carreras", false);
        RUTAS.put("/facultades", false);
        RUTAS.put("/usuarios", false);
        RUTAS.put("/auditoria", false);
        RUTAS.put("/mi-portal", false);
        RUTAS.put("/perfil", false);
        RUTAS.put("/estadisticas", false);
    }

    static final List<String> RUTAS_INTERNAS = List.of("/h2-console", "/actuator", "/actuator/env", "/actuator/heapdump",
            "/database/titulos.sql", "/WEB-INF/views/home.jsp", "/application.properties", "/certificados/firma-rector-prueba.p12",
            "/.git/config", "/swagger-ui.html", "/v3/api-docs");

    static int rutasPublicas = 0;
    static final List<String> PUERTOS_ABIERTOS = new ArrayList<>();

    static void pruebasSuperficie() {
        Cliente anon = new Cliente("anonimo");
        for (Map.Entry<String, Boolean> e : RUTAS.entrySet()) {
            Resp r = anon.get(e.getKey());
            boolean abre = r.status() == 200;
            if (abre) rutasPublicas++;
            caso(SUP, "SEC-S08", (e.getValue() ? "Ruta pública abre sin sesión: " : "Ruta privada pide sesión: ") + e.getKey(),
                    e.getValue() ? "200" : "302 -> /", r.status() + (r.location().isEmpty() ? "" : " -> " + r.rutaRedireccion()),
                    e.getValue() ? abre : r.redirigeA("/"));
        }
        for (String ruta : RUTAS_INTERNAS) {
            Resp r = general.get(ruta);
            caso(SUP, "SEC-S08", "No se expone " + ruta, "404 (o sin contenido)", String.valueOf(r.status()),
                    r.status() == 404 || r.status() == 403 || (r.status() >= 300 && r.status() < 400));
        }
        Resp trace = anon.metodo("TRACE", "/");
        caso(SUP, "SEC-S08", "El método TRACE está deshabilitado", "405", String.valueOf(trace.status()),
                trace.status() == 405 || trace.status() == 403 || trace.status() == 501);

        Resp v = anon.get("/verificar");
        for (String[] h : new String[][] {{"X-Content-Type-Options", "nosniff"}, {"X-Frame-Options", "DENY"},
                {"Referrer-Policy", "same-origin"}, {"Permissions-Policy", "camera=()"}}) {
            String valor = v.headers() == null ? "" : v.headers().firstValue(h[0]).orElse("");
            caso(SUP, "SEC-S08", "Cabecera de seguridad " + h[0], h[1], valor.isEmpty() ? "falta" : valor, valor.contains(h[1]));
        }
        String server = v.headers() == null ? "" : v.headers().firstValue("server").orElse("");
        caso(SUP, "SEC-S08", "La respuesta no revela el servidor ni su versión", "sin cabecera Server",
                server.isEmpty() ? "sin cabecera" : server, server.isEmpty() || !server.matches(".*\\d.*"));

        Resp err = secretario.get("/titulos/abc/pdf");
        boolean traza = err.body().contains("Exception") || err.body().contains("at com.example") || err.body().contains("at org.springframework");
        cond(SUP, "SEC-S08", "Un error no muestra la traza del programa", "4xx sin traza", err,
                err.status() >= 400 && err.status() < 500 && !traza, traza ? "muestra traza" : "sin traza");
        Resp noHay = general.get("/ruta-que-no-existe-" + SUFIJO);
        boolean traza2 = noHay.body().contains("Exception") || noHay.body().contains("at org.");
        // Con sesión, una ruta que no está en la matriz de permisos se rechaza (403) antes de buscarla
        cond(SUP, "SEC-S08", "Una ruta inexistente se rechaza sin traza", "403 o 404", noHay,
                (noHay.status() == 404 || noHay.status() == 403) && !traza2, traza2 ? "muestra traza" : "");

        int puertoSitio = URI.create(BASE).getPort() < 0 ? 80 : URI.create(BASE).getPort();
        for (int p : new int[] {puertoSitio, 3306, 33060, 8080, 8099, 9091, 5005}) {
            if (puertoAbierto(p) && !PUERTOS_ABIERTOS.contains(p + "")) PUERTOS_ABIERTOS.add(String.valueOf(p));
        }
    }

    static boolean puertoAbierto(int puerto) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("localhost", puerto), 300);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // =====================================================================  tiempo de respuesta

    record Meta(String nombre, long metaMs) {}

    static final Map<String, Long> METAS = new LinkedHashMap<>();

    static Map<String, long[]> medirTiempos() {
        Map<String, long[]> t = new LinkedHashMap<>();
        medir(t, "GET  /home (Secretario)", 500, 30, () -> secretario.get("/home"));
        medir(t, "GET  /titulos (Secretario)", 500, 30, () -> secretario.get("/titulos"));
        medir(t, "GET  /graduados (Secretario)", 500, 30, () -> secretario.get("/graduados"));
        medir(t, "GET  /usuarios (Administrador Local)", 500, 30, () -> local.get("/usuarios"));
        medir(t, "GET  /auditoria (Administrador Local)", 500, 30, () -> local.get("/auditoria"));
        medir(t, "GET  /estadisticas (Administrador General)", 500, 30, () -> general.get("/estadisticas"));
        medir(t, "GET  /perfil", 500, 30, () -> rector.get("/perfil"));
        if (tFirmar != null) medir(t, "GET  /titulos/{id}/pdf (firmado)", 1000, 30, () -> secretario.get("/titulos/" + tFirmar.id() + "/pdf"));
        medir(t, "GET  /mi-portal (Graduado)", 500, 30, () -> graduado.get("/mi-portal"));
        Cliente anon = new Cliente("anonimo");
        if (tFirmar != null) {
            medir(t, "GET  /verificar/{codigo}", 500, 20, () -> anon.get("/verificar/" + tFirmar.codigo()));
            medir(t, "GET  /api/publico/titulos/{codigo}", 500, 15, () -> anon.get("/api/publico/titulos/" + tFirmar.codigo()));
        }
        if (pdfFirmado != null) {
            medir(t, "POST /verificar/pdf (firma digital)", 2000, 15,
                    () -> anon.archivo("/verificar/pdf", "archivo", "titulo.pdf", "application/pdf", pdfFirmado));
        }
        String csv = "documento,nombre,universidad,carrera,fecha_graduacion\n";
        StringBuilder sb = new StringBuilder(csv);
        for (int i = 0; i < 200; i++) {
            sb.append("MTC-").append(SUFIJO).append('-').append(i).append(",Masivo ").append(i).append(',')
                    .append("Universidad Que No Existe").append(',').append(carreraNombre).append(",2025-12-15\n");
        }
        byte[] csv200 = sb.toString().getBytes(StandardCharsets.UTF_8);
        medir(t, "POST carga masiva 200 filas (validación)", 3000, 5,
                () -> secretario.archivoModo("/graduados/carga-masiva", "validar", "200.csv", csv200));
        return t;
    }

    static void medir(Map<String, long[]> t, String nombre, long metaMs, int n, java.util.function.Supplier<Resp> accion) {
        accion.get(); // calentamiento
        long[] v = new long[n];
        int fallos = 0;
        for (int i = 0; i < n; i++) {
            Resp r = accion.get();
            v[i] = r.us();
            if (r.status() < 0 || r.status() >= 400) fallos++;
        }
        java.util.Arrays.sort(v);
        t.put(nombre, v);
        METAS.put(nombre, metaMs);
        System.out.printf("[tiempo] %-42s p50=%5.1f ms p95=%6.1f ms (n=%d, meta < %d ms)%s%n", nombre,
                percentil(v, 50) / 1000.0, percentil(v, 95) / 1000.0, n, metaMs, fallos > 0 ? "  " + fallos + " respuestas con error" : "");
        if (fallos > 0) aviso(nombre + ": " + fallos + " de " + n + " respuestas con código >= 400");
    }

    static long percentil(long[] ordenados, double p) {
        if (ordenados.length == 0) return 0;
        int i = (int) Math.ceil(p / 100.0 * ordenados.length) - 1;
        return ordenados[Math.max(0, Math.min(i, ordenados.length - 1))];
    }

    // =====================================================================  límite de solicitudes

    static void pruebasLimite(Map<String, long[]> tiempos) {
        probandoLimite = true;
        Cliente anon = new Cliente("anonimo");
        int primero429 = -1;
        for (int i = 1; i <= 61; i++) {
            Resp r = anon.get("/api/publico/titulos/" + "0".repeat(32));
            if (r.status() == 429 && primero429 < 0) primero429 = i;
        }
        caso(INT, "SEC-S08", "Probar códigos al azar se frena: la consulta 61 del minuto da 429", "429 en la 61",
                primero429 < 0 ? "nunca 429" : "429 en la " + primero429, primero429 == 61);

        long[] v = new long[10];
        int login429 = -1;
        for (int i = 1; i <= 11; i++) {
            Cliente c = new Cliente("fuerza-bruta");
            Resp r = c.form("/login", "correo", "prueba2@gmail.com", "password", "intento-" + i);
            if (i <= 10) v[i - 1] = r.us();
            if (r.status() == 429 && login429 < 0) login429 = i;
        }
        caso(INT, "SEC-S08", "Fuerza bruta al login se frena: el intento 11 del minuto da 429", "429 en el 11",
                login429 < 0 ? "nunca 429" : "429 en el " + login429, login429 == 11);
        java.util.Arrays.sort(v);
        tiempos.put("POST /login (BCrypt)", v);
        METAS.put("POST /login (BCrypt)", 500L);
        probandoLimite = false;
    }

    // =====================================================================  limpieza

    static void limpiar() {
        int fallas = 0;
        for (Integer id : TITULOS) {
            if (TITULOS_ELIMINADOS.contains(id)) continue;
            if (secretario.form("/titulos/eliminar", "id", String.valueOf(id)).status() != 302) fallas++;
        }
        // La cuenta del graduado apunta a su registro: se borra antes que los graduados
        if (idGraduadoCuenta != null && local.get("/usuarios/eliminar?id=" + idGraduadoCuenta).status() != 302) fallas++;
        // El Secretario borra los graduados mientras su cuenta todavía existe
        for (Integer id : GRADUADOS) {
            if (secretario.get("/graduados/eliminar?id=" + id).status() != 302) fallas++;
        }
        if (idSecretario != null && local.get("/usuarios/eliminar?id=" + idSecretario).status() != 302) fallas++;
        if (idCarrera != null && local.get("/carreras/eliminar?id=" + idCarrera).status() != 302) fallas++;
        if (idFacultad != null && local.get("/facultades/eliminar?id=" + idFacultad).status() != 302) fallas++;
        if (idRector != null && local.get("/usuarios/eliminar?id=" + idRector).status() != 302) fallas++;
        // El Administrador General borra al Administrador Local y luego la universidad
        if (idLocal != null && general.get("/usuarios/eliminar?id=" + idLocal).status() != 302) fallas++;
        if (idUniversidad != null && general.get("/universidades/eliminar?id=" + idUniversidad).status() != 302) fallas++;
        boolean quedan = general.get("/universidades").body().contains(uniNombre);
        if (fallas > 0 || quedan) aviso("La limpieza no pudo borrar todo (" + fallas + " fallas); revisar datos con 'Metricas " + LETRAS + "'.");
        else System.out.println("Datos de la corrida eliminados.");
    }

    // =====================================================================  reporte

    static final StringBuilder REPORTE = new StringBuilder();

    static void linea(String s) { REPORTE.append(s).append(System.lineSeparator()); }

    static String pct(long a, long b) { return b == 0 ? "-" : String.format("%d/%d = %.1f%%", a, b, 100.0 * a / b); }

    static void imprimirReporte(Map<String, long[]> tiempos) throws IOException {
        String raya = "=".repeat(100);
        linea(raya);
        linea(" Metricas de calidad - Caso 9 Sistema Digital de Titulos Universitarios (ISO/IEC 25010 / 25023)");
        linea(" " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + "  -  " + BASE);
        linea(raya);

        for (String m : List.of(CF, CONF, INT, SUP)) {
            List<Prueba> ps = PRUEBAS.stream().filter(p -> p.metrica().equals(m)).toList();
            long ok = ps.stream().filter(Prueba::ok).count();
            linea("");
            linea("--- " + m + " (" + ok + "/" + ps.size() + ") ---");
            for (Prueba p : ps) {
                linea(String.format("  [%s] %-10s %-74s esperado %-28s obtenido %s", p.ok() ? "OK" : "XX", p.hu(), p.nombre(),
                        p.esperado(), p.obtenido()));
            }
        }

        linea("");
        linea("--- Tiempo de respuesta (ms) ---");
        linea(String.format("  %-44s %8s %8s %8s %8s  %s", "Operacion", "p50", "p95", "max", "meta", ""));
        int cumplen = 0;
        String masLento = "";
        long p95Max = -1;
        for (Map.Entry<String, long[]> e : tiempos.entrySet()) {
            long[] v = e.getValue();
            long meta = METAS.getOrDefault(e.getKey(), 500L);
            long p95 = percentil(v, 95);
            boolean ok = p95 / 1000.0 < meta;
            if (ok) cumplen++;
            if (p95 > p95Max && meta == 500L) {
                p95Max = p95;
                masLento = e.getKey().trim();
            }
            linea(String.format("  %-44s %8.1f %8.1f %8.1f %8s  %s", e.getKey(), percentil(v, 50) / 1000.0, p95 / 1000.0,
                    v.length == 0 ? 0 : v[v.length - 1] / 1000.0, "<" + meta, ok ? "OK" : "NO CUMPLE"));
        }

        if (!DETALLE_5XX.isEmpty()) {
            linea("");
            linea("--- Respuestas 5xx (errores del servidor) ---");
            DETALLE_5XX.forEach(d -> linea("  " + d));
        }
        if (!AVISOS.isEmpty()) {
            linea("");
            linea("--- Avisos ---");
            AVISOS.forEach(a -> linea("  " + a));
        }

        // Completitud: HU cuyas pruebas funcionales pasan todas
        Map<String, Boolean> hu = new LinkedHashMap<>();
        for (Prueba p : PRUEBAS) {
            if (p.metrica().equals(CF)) hu.merge(p.hu(), p.ok(), Boolean::logicalAnd);
        }
        long huOk = hu.values().stream().filter(b -> b).count();
        long cfOk = PRUEBAS.stream().filter(p -> p.metrica().equals(CF) && p.ok()).count();
        long cfN = PRUEBAS.stream().filter(p -> p.metrica().equals(CF)).count();
        long coOk = PRUEBAS.stream().filter(p -> p.metrica().equals(CONF) && p.ok()).count();
        long coN = PRUEBAS.stream().filter(p -> p.metrica().equals(CONF)).count();
        long inOk = PRUEBAS.stream().filter(p -> p.metrica().equals(INT) && p.ok()).count();
        long inN = PRUEBAS.stream().filter(p -> p.metrica().equals(INT)).count();
        long suOk = PRUEBAS.stream().filter(p -> p.metrica().equals(SUP) && p.ok()).count();
        long suN = PRUEBAS.stream().filter(p -> p.metrica().equals(SUP)).count();

        linea("");
        linea(raya);
        linea(" RESUMEN");
        linea(raya);
        linea(String.format(" %-24s %-48s %s", "Metrica", "Formula", "Resultado"));
        linea(String.format(" %-24s %-48s %s", "Completitud funcional", "HU con todas sus pruebas OK / HU medidas", pct(huOk, hu.size())));
        String huFallan = String.join(", ", hu.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).toList());
        if (!huFallan.isEmpty()) linea(String.format(" %-24s %-48s %s", "", "HU con alguna falla", huFallan));
        linea(String.format(" %-24s %-48s %s", "Correccion funcional", "pruebas funcionales OK / ejecutadas", pct(cfOk, cfN)));
        linea(String.format(" %-24s %-48s %s", "Confidencialidad", "accesos indebidos rechazados / intentos", pct(coOk, coN)));
        linea(String.format(" %-24s %-48s %s", "Integridad", "entradas maliciosas o invalidas rechazadas / probadas", pct(inOk, inN)));
        linea(String.format(" %-24s %-48s %s", "Superficie de ataque", "rutas de pantalla que expone el sitio", RUTAS.size() + " rutas, " + rutasPublicas + " sin sesion"));
        linea(String.format(" %-24s %-48s %s", "", "puertos abiertos encontrados (localhost)", String.join(", ", PUERTOS_ABIERTOS)));
        linea(String.format(" %-24s %-48s %s", "", "pruebas de exposicion superadas", pct(suOk, suN)));
        linea(String.format(" %-24s %-48s %s", "Tasa de errores", "respuestas 5xx o fallidas / peticiones", pct(erroresServidor, peticiones)));
        linea(String.format(" %-24s %-48s %.1f ms (%s)", "Tiempo de respuesta", "p95 de la pantalla mas lenta (meta < 500 ms)", p95Max / 1000.0, masLento));
        linea(String.format(" %-24s %-48s %d/%d", "", "operaciones que cumplen su meta", cumplen, tiempos.size()));
        linea("");
        linea(" Escaneo completo de puertos con nmap: metricas\\escaneo_puertos.bat");
        linea(raya);

        Files.createDirectories(SALIDA.toAbsolutePath().getParent());
        Files.writeString(SALIDA, REPORTE.toString(), StandardCharsets.UTF_8);
        System.out.println();
        String texto = REPORTE.toString();
        System.out.println(texto.substring(texto.indexOf(" RESUMEN") - 102));
        System.out.println("Detalle en " + SALIDA.toAbsolutePath());
    }
}
