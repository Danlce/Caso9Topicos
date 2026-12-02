package com.example.proyecto.selenium;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestMethodOrder;
import org.openqa.selenium.Alert;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

import com.example.proyecto.auditoria.AuditoriaRepository;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.portal.TituloPdfService;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.TituloPdfRepository;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.service.UsuarioService;

/**
 * QA – Pruebas de calidad con Selenium (navegador Chrome real) sobre el sitio levantado
 * en un puerto aleatorio con H2. Cubren los flujos de las HU de punta a punta y miden:
 *   - Corrección funcional: cada flujo de usuario termina como pide su HU.
 *   - Tiempo de respuesta percibido: carga de cada pantalla en el navegador (Navigation Timing).
 *   - Usabilidad básica: título, idioma y etiquetas de los campos.
 * Deja capturas y el resumen en target/selenium/.
 *
 * Correr:  mvnw test -Pselenium            (sin ventana)
 *          mvnw test -Pselenium -Dselenium.visible=true   (viendo el navegador)
 */
@Tag("selenium")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:selenium;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "app.seguridad.limite-login-por-minuto=1000",
        "app.seguridad.limite-portal-por-minuto=1000"
})
class CalidadSeleniumTest {

    static final String CLAVE = "Clave-Selenium-1";
    static final Path SALIDA = Path.of("target", "selenium");
    static final long META_CARGA_MS = 2000;

    /** Resultado de cada flujo y tiempos de carga, para el resumen. */
    static final Map<String, String> RESULTADOS = new LinkedHashMap<>();
    static final Map<String, List<Long>> CARGAS = new LinkedHashMap<>();

    @LocalServerPort int puerto;

    @Autowired TituloPdfService pdfService;
    @Autowired TituloPdfRepository tituloPdfRepository;
    @Autowired TituloRepository tituloRepository;
    @Autowired GraduadoRepository graduadoRepository;
    @Autowired CarreraRepository carreraRepository;
    @Autowired FacultadRepository facultadRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired UniversidadRepository universidadRepository;
    @Autowired AuditoriaRepository auditoriaRepository;
    @Autowired UsuarioService usuarioService;

    WebDriver driver;
    WebDriverWait wait;
    String base;
    Universidad utp;
    Graduado cristina, otro;
    Titulo firmado, pendiente, ajeno;

    // ================================================================ preparación

    @BeforeAll
    static void carpetas() throws IOException {
        Files.createDirectories(SALIDA.resolve("capturas"));
    }

    @BeforeEach
    void preparar() {
        base = "http://localhost:" + puerto;
        sembrarDatos();
        ChromeOptions op = new ChromeOptions();
        if (!Boolean.getBoolean("selenium.visible")) {
            op.addArguments("--headless=new");
        }
        op.addArguments("--window-size=1366,900", "--no-sandbox", "--disable-dev-shm-usage", "--lang=es");
        driver = new ChromeDriver(op);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @AfterEach
    void cerrar(TestInfo info) throws IOException {
        if (driver != null) {
            captura(info.getTestMethod().map(m -> m.getName()).orElse("prueba") + "_final");
            driver.quit();
        }
    }

    void sembrarDatos() {
        auditoriaRepository.deleteAll();
        tituloPdfRepository.deleteAll();
        tituloRepository.deleteAll();
        carreraRepository.deleteAll();
        facultadRepository.deleteAll();
        usuarioRepository.deleteAll();
        graduadoRepository.deleteAll();
        universidadRepository.deleteAll();

        utp = new Universidad();
        utp.setNombre("Universidad Tecnológica de Panamá");
        utp.setTipo("Pública");
        utp.setEstado("Activa");
        utp = universidadRepository.save(utp);

        Usuario rector = usuario("Rectora Selenium", "rector@selenium.test", "Rector", null);
        usuario("Admin Selenium", "admin@selenium.test", "Administrador Local", null);
        usuario("Secretaria Selenium", "secretario@selenium.test", "Secretario", null);
        usuario("General Selenium", "general@selenium.test", "Administrador General", null);

        Facultad f = new Facultad();
        f.setNombre("Facultad de Sistemas");
        f.setUniversidad(utp);
        f.setRector(rector);
        f = facultadRepository.save(f);
        Carrera c = new Carrera();
        c.setNombre("Ingeniería de Software");
        c.setEstado("Activa");
        c.setFacultad(f);
        carreraRepository.save(c);

        cristina = graduado("Cristina Jordán", "8-1032-41");
        otro = graduado("Otra Persona", "8-2000-99");
        usuario("Cristina Jordán", "graduado@selenium.test", "Graduado", "8-1032-41");

        firmado = titulo(cristina, "Firmado", "A1B2C3D4E5F60718293A4B5C6D7E8F90");
        firmado.setRector(rector);
        firmado = tituloRepository.save(firmado);
        pendiente = titulo(cristina, "Pendiente", "0F1E2D3C4B5A69788796A5B4C3D2E1F0");
        ajeno = titulo(otro, "Firmado", "11112222333344445555666677778888");
    }

    Usuario usuario(String nombre, String correo, String rol, String documentoGraduado) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setCorreo(correo);
        u.setPassword(CLAVE);
        u.setRol(rol);
        u.setEstado("Activo");
        if (com.example.proyecto.seguridad.Roles.local(rol)) u.setUniversidad(utp);
        return documentoGraduado == null ? usuarioService.guardar(u) : usuarioService.guardar(u, documentoGraduado);
    }

    Graduado graduado(String nombre, String documento) {
        Graduado g = new Graduado();
        g.setNombre(nombre);
        g.setDocumento(documento);
        g.setCarrera("Ingeniería de Software");
        g.setFecha_graduacion(LocalDate.of(2025, 12, 15));
        g.setUniversidad(utp);
        return graduadoRepository.save(g);
    }

    Titulo titulo(Graduado g, String estado, String codigo) {
        Titulo t = new Titulo();
        t.setGraduado(g);
        t.setUniversidad(utp);
        t.setCarrera("Ingeniería de Software");
        t.setFecha_emision("2025-12-20");
        t.setEstado(estado);
        t.setCodigo_verificacion(codigo);
        return tituloRepository.save(t);
    }

    // ================================================================ utilidades del navegador

    void abrir(String ruta) {
        driver.get(base + ruta);
        wait.until(d -> "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
    }

    /** Duración de la carga de la página actual según el navegador (Navigation Timing), en ms. */
    long duracionCarga() {
        Object v = ((JavascriptExecutor) driver).executeScript(
                "const n = performance.getEntriesByType('navigation')[0]; return n ? Math.round(n.duration) : -1;");
        return ((Number) v).longValue();
    }

    void entrar(String correo) {
        abrir("/login");
        driver.findElement(By.id("correo")).sendKeys(correo);
        driver.findElement(By.id("password")).sendKeys(CLAVE);
        driver.findElement(By.cssSelector("#loginForm [type=submit]")).click();
        wait.until(d -> !d.getCurrentUrl().endsWith("/login"));
    }

    String ruta() {
        return driver.getCurrentUrl().substring(base.length());
    }

    void valor(String id, String valor) {
        ((JavascriptExecutor) driver).executeScript(
                "const e = document.getElementById(arguments[0]); e.value = arguments[1];"
                        + "e.dispatchEvent(new Event('input', {bubbles: true})); e.dispatchEvent(new Event('change', {bubbles: true}));",
                id, valor);
    }

    void aceptarAlertaSiHay() {
        try {
            Alert a = new WebDriverWait(driver, Duration.ofMillis(800)).until(ExpectedConditions.alertIsPresent());
            a.accept();
        } catch (Exception ignorado) {
            // no hubo alerta
        }
    }

    void captura(String nombre) throws IOException {
        byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        Files.write(SALIDA.resolve("capturas").resolve(nombre + ".png"), png);
    }

    WebElement filaDe(String texto) {
        return wait.until(d -> d.findElements(By.cssSelector("table tbody tr")).stream()
                .filter(tr -> tr.getText().contains(texto)).findFirst().orElse(null));
    }

    static void registrar(String hu, String flujo) {
        RESULTADOS.put(hu + " | " + flujo, "OK");
    }

    // ================================================================ flujos (corrección funcional)

    @Test
    @Order(1)
    @DisplayName("HU-LOGIN: cada rol entra a su pantalla y una clave incorrecta no entra")
    void inicioDeSesion() throws IOException {
        entrar("admin@selenium.test");
        assertThat(ruta()).startsWith("/home");
        captura("01_admin_home");
        driver.manage().deleteAllCookies();

        entrar("graduado@selenium.test");
        assertThat(ruta()).startsWith("/mi-portal");
        driver.manage().deleteAllCookies();

        abrir("/login");
        driver.findElement(By.id("correo")).sendKeys("admin@selenium.test");
        driver.findElement(By.id("password")).sendKeys("incorrecta");
        driver.findElement(By.cssSelector("#loginForm [type=submit]")).click();
        wait.until(ExpectedConditions.urlContains("error"));
        captura("01_login_incorrecto");
        registrar("HU-LOGIN", "Inicio de sesión por rol y clave incorrecta");
    }

    @Test
    @Order(2)
    @DisplayName("HU-GRAD: el Secretario registra un graduado desde el formulario")
    void registrarGraduado() throws IOException {
        entrar("secretario@selenium.test");
        abrir("/graduados");
        driver.findElement(By.xpath("//button[contains(.,'Agregar Graduado')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("modalGraduado")));
        driver.findElement(By.id("documento")).sendKeys("8-999-1234");
        driver.findElement(By.id("nombre")).sendKeys("Juan Pérez");
        driver.findElement(By.id("carrera")).sendKeys("Ingeniería de Software");
        valor("fecha_graduacion", "2026-07-09");
        new Select(driver.findElement(By.id("idUniversidad"))).selectByValue(utp.getIdUniversidad().toString());
        captura("02_formulario_graduado");
        driver.findElement(By.xpath("//form[@id='formGraduado']//button[@type='submit']")).click();
        aceptarAlertaSiHay();

        WebElement fila = filaDe("8-999-1234");
        assertThat(fila.getText()).contains("Juan Pérez");
        assertThat(graduadoRepository.findByDocumento("8-999-1234")).isPresent();
        registrar("HU-GRAD", "Registrar graduado desde el formulario");
    }

    @Test
    @Order(3)
    @DisplayName("HU-TIT: el Secretario crea un título, queda Pendiente y con código de verificación")
    void crearTitulo() throws IOException {
        entrar("secretario@selenium.test");
        abrir("/titulos");
        driver.findElement(By.xpath("//button[contains(.,'Agregar Título')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("modalTitulo")));
        new Select(driver.findElement(By.id("graduadoTitulo"))).selectByValue(otro.getIdGraduado().toString());
        new Select(driver.findElement(By.id("universidadNuevo"))).selectByValue(utp.getIdUniversidad().toString());
        wait.until(d -> d.findElement(By.id("carreraNuevo")).isEnabled());
        new Select(driver.findElement(By.id("carreraNuevo"))).selectByValue("Ingeniería de Software");
        valor("fechaEmision", "2026-11-29");
        captura("03_formulario_titulo");
        driver.findElement(By.xpath("//form[@id='formTitulo']//button[@type='submit']")).click();
        aceptarAlertaSiHay();

        wait.until(d -> tituloRepository.findAll().size() == 4);
        Titulo nuevo = tituloRepository.findAll().stream()
                .filter(t -> t.getFecha_emision().equals("2026-11-29")).findFirst().orElseThrow();
        assertThat(nuevo.getCodigo_verificacion()).matches("[0-9A-Fa-f]{32}");
        assertThat(filaDe(nuevo.getCodigo_verificacion()).getText()).contains("Pendiente").contains("Otra Persona");
        registrar("HU-TIT", "Crear título con código de verificación");
    }

    @Test
    @Order(4)
    @DisplayName("HU-FIRMA: el Rector dibuja su firma y el título pasa a Firmado")
    void rectorFirma() throws IOException {
        entrar("rector@selenium.test");
        abrir("/titulos");
        driver.findElement(By.cssSelector("button[onclick*=\"abrirModalFirma('" + pendiente.getIdTitulo() + "')\"]")).click();
        WebElement canvas = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("canvasFirma")));
        try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        new Actions(driver).moveToElement(canvas, -80, 10).clickAndHold()
                .moveByOffset(40, -25).moveByOffset(40, 30).moveByOffset(50, -20).release().perform();
        captura("04_firma_dibujada");
        driver.findElement(By.xpath("//form[@id='formFirma']//button[@type='submit']")).click();
        aceptarAlertaSiHay();

        wait.until(d -> "Firmado".equals(tituloRepository.findById(pendiente.getIdTitulo()).orElseThrow().getEstado()));
        assertThat(filaDe(pendiente.getCodigo_verificacion()).getText()).contains("Firmado");
        registrar("HU-FIRMA", "Rector firma dibujando en el lienzo");
    }

    @Test
    @Order(5)
    @DisplayName("HU-EP07-02: cualquier persona verifica un título por su código")
    void verificarPorCodigo() throws IOException {
        abrir("/verificar");
        driver.findElement(By.id("codigo")).sendKeys(firmado.getCodigo_verificacion());
        driver.findElement(By.xpath("//button[contains(.,'Verificar código')]")).click();
        WebElement r = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tituloResultado")));
        assertThat(r.getText()).contains("Título válido");
        captura("05_verificar_codigo_valido");

        abrir("/verificar");
        driver.findElement(By.id("codigo")).sendKeys("0000000000000000000000000000ABCD");
        driver.findElement(By.xpath("//button[contains(.,'Verificar código')]")).click();
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tituloResultado"))).getText())
                .doesNotContain("Título válido");
        registrar("HU-EP07-02", "Verificación pública por código");
    }

    @Test
    @Order(6)
    @DisplayName("HU-09-03: al subir el PDF el portal comprueba la firma digital")
    void verificarPdfFirmado() throws IOException {
        byte[] pdf = pdfService.obtener(firmado, base).getArchivo();
        Path archivo = Files.createTempFile("titulo-firmado", ".pdf");
        Files.write(archivo, pdf);

        abrir("/verificar");
        driver.findElement(By.id("archivo")).sendKeys(archivo.toAbsolutePath().toString());
        driver.findElement(By.xpath("//button[contains(.,'Verificar documento')]")).click();
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tituloResultado"))).getText())
                .contains("Título válido");
        assertThat(driver.findElement(By.id("firmaDigital")).getText()).contains("Válida");
        captura("06_verificar_pdf_firma_valida");

        byte[] alterado = pdf.clone();
        int pos = new String(alterado, StandardCharsets.ISO_8859_1).indexOf("stream") + 20;
        alterado[pos] ^= 0x01;
        Files.write(archivo, alterado);
        abrir("/verificar");
        driver.findElement(By.id("archivo")).sendKeys(archivo.toAbsolutePath().toString());
        driver.findElement(By.xpath("//button[contains(.,'Verificar documento')]")).click();
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tituloResultado"))).getText())
                .doesNotContain("Título válido");
        captura("06_verificar_pdf_alterado");
        Files.deleteIfExists(archivo);
        registrar("HU-09-03", "Firma digital válida y PDF alterado detectado");
    }

    @Test
    @Order(7)
    @DisplayName("HU-09-02: el graduado ve solo sus títulos y no entra a la gestión")
    void portalDelGraduado() throws IOException {
        entrar("graduado@selenium.test");
        String texto = driver.findElement(By.tagName("body")).getText();
        assertThat(driver.getPageSource()).contains(firmado.getCodigo_verificacion());
        assertThat(driver.getPageSource()).doesNotContain(ajeno.getCodigo_verificacion());
        assertThat(texto).contains("Firmado");
        assertThat(driver.findElements(By.xpath("//a[contains(.,'Descargar PDF')]"))).isNotEmpty();
        captura("07_mi_portal");

        abrir("/titulos");
        assertThat(ruta()).startsWith("/mi-portal");
        abrir("/auditoria");
        assertThat(ruta()).startsWith("/mi-portal");
        registrar("HU-09-02", "Portal del graduado: solo sus títulos");
    }

    @Test
    @Order(8)
    @DisplayName("HU-09-01: el Secretario anula un título y el Administrador Local consulta su historial")
    void auditoria() throws IOException {
        entrar("secretario@selenium.test");
        abrir("/titulos");
        driver.findElement(By.cssSelector("button[onclick='abrirModalEditarTitulo(this)'][data-id='" + pendiente.getIdTitulo() + "']"))
                .click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("modalEditarTitulo")));
        new Select(driver.findElement(By.cssSelector("#modalEditarTitulo select[name='estado']"))).selectByValue("Anulado");
        driver.findElement(By.xpath("//div[@id='modalEditarTitulo']//button[@type='submit']")).click();
        aceptarAlertaSiHay();
        wait.until(d -> "Anulado".equals(tituloRepository.findById(pendiente.getIdTitulo()).orElseThrow().getEstado()));

        entrar("admin@selenium.test");
        abrir("/titulos");
        filaDe(pendiente.getCodigo_verificacion()).findElement(By.xpath(".//a[contains(.,'Historial')]")).click();
        wait.until(ExpectedConditions.urlContains("/auditoria"));
        String pagina = driver.findElement(By.tagName("body")).getText();
        assertThat(driver.getPageSource()).contains("au-ANULAR");
        assertThat(pagina).contains("secretario@selenium.test");
        captura("08_auditoria_historial");
        registrar("HU-09-01", "Historial de auditoría de un título");
    }

    // ================================================================ tiempo de respuesta y usabilidad

    @Test
    @Order(9)
    @DisplayName("Tiempo de carga de cada pantalla en el navegador (p95 < 2 s)")
    void tiemposDeCarga() {
        entrar("admin@selenium.test");
        medir(List.of("/home", "/titulos", "/universidades", "/usuarios", "/estadisticas", "/auditoria", "/perfil"));
        entrar("secretario@selenium.test");
        medir(List.of("/graduados", "/graduados/carga-masiva"));
        entrar("general@selenium.test");
        medir(List.of("/estadisticas"));
        driver.manage().deleteAllCookies();
        medir(List.of("/verificar", "/verificar/" + firmado.getCodigo_verificacion(), "/login"));
        entrar("graduado@selenium.test");
        medir(List.of("/mi-portal"));

        for (Map.Entry<String, List<Long>> e : CARGAS.entrySet()) {
            assertThat(p95(e.getValue())).as("p95 de " + e.getKey()).isLessThan(META_CARGA_MS);
        }
        registrar("RENDIM", "Carga de " + CARGAS.size() + " pantallas bajo " + META_CARGA_MS + " ms");
    }

    void medir(List<String> rutas) {
        for (String r : rutas) {
            List<Long> v = new ArrayList<>();
            abrir(r); // calentamiento
            for (int i = 0; i < 5; i++) {
                abrir(r);
                v.add(duracionCarga());
            }
            CARGAS.put(r.replaceAll("/[0-9A-F]{32}$", "/{codigo}"), v);
        }
    }

    @Test
    @Order(10)
    @DisplayName("Usabilidad básica: cada pantalla tiene título, idioma y campos con etiqueta")
    void usabilidadBasica() {
        List<String> problemas = new ArrayList<>();
        revisar("/login", problemas);
        revisar("/verificar", problemas);
        entrar("admin@selenium.test");
        for (String r : List.of("/home", "/titulos", "/usuarios", "/auditoria", "/perfil")) {
            revisar(r, problemas);
        }
        entrar("secretario@selenium.test");
        revisar("/graduados", problemas);
        RESULTADOS.put("USABIL | Título, lang y etiquetas en 8 pantallas",
                problemas.isEmpty() ? "OK" : "OBSERVACIONES: " + String.join("; ", problemas));
        // Las faltas de etiquetas se reportan como observación; título e idioma son obligatorios
        assertThat(problemas).noneMatch(p -> p.contains("sin <title>") || p.contains("sin lang"));
    }

    @Test
    @Order(11)
    @DisplayName("FLUJO: el Rector devuelve un título con motivo y el Secretario lo corrige")
    void devolverYCorregir() throws IOException {
        Titulo nuevo = pendiente; // los datos se vuelven a sembrar antes de cada prueba
        entrar("rector@selenium.test");
        abrir("/titulos");
        filaDe(nuevo.getCodigo_verificacion()).findElement(By.xpath(".//button[contains(.,'Devolver')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("modalDevolver")));
        driver.findElement(By.id("motivoDevolucion")).sendKeys("Revisar la fecha de emisión");
        captura("11_devolver_motivo");
        driver.findElement(By.xpath("//div[@id='modalDevolver']//button[@type='submit']")).click();
        wait.until(d -> "Devuelto".equals(tituloRepository.findById(nuevo.getIdTitulo()).orElseThrow().getEstado()));

        entrar("secretario@selenium.test");
        abrir("/titulos");
        assertThat(filaDe(nuevo.getCodigo_verificacion()).getText()).contains("Devuelto").contains("Revisar la fecha");
        filaDe(nuevo.getCodigo_verificacion()).findElement(By.xpath(".//button[contains(.,'Corregir')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("modalEditarTitulo")));
        valor("editarFechaEmision", "2026-11-30");
        driver.findElement(By.xpath("//div[@id='modalEditarTitulo']//button[@type='submit']")).click();
        aceptarAlertaSiHay();
        wait.until(d -> "Pendiente".equals(tituloRepository.findById(nuevo.getIdTitulo()).orElseThrow().getEstado()));
        captura("11_corregido_pendiente");
        registrar("FLUJO", "Devolución con motivo y corrección del Secretario");
    }

    @Test
    @Order(12)
    @DisplayName("COMPARTIR: el graduado genera el enlace público y el PDF se abre sin sesión")
    void compartirTitulo() throws IOException {
        entrar("graduado@selenium.test");
        driver.findElement(By.cssSelector("button.mp-compartir[data-id='" + firmado.getIdTitulo() + "']")).click();
        WebElement enlace = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("url-" + firmado.getIdTitulo())));
        wait.until(d -> !enlace.getAttribute("value").isBlank());
        String url = enlace.getAttribute("value");
        assertThat(url).endsWith("/verificar/" + firmado.getCodigo_verificacion());
        captura("12_compartir_enlace");

        driver.manage().deleteAllCookies(); // sin sesión, como lo abriría otra persona
        driver.get(url);
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tituloResultado"))).getText())
                .contains("Título válido");
        assertThat(driver.findElements(By.id("descargarPdfFirmado"))).isNotEmpty();
        captura("12_enlace_publico");
        registrar("COMPARTIR", "Enlace público del título sin iniciar sesión");
    }

    @Test
    @Order(13)
    @DisplayName("PERFIL: todos los roles tienen Perfil y solo allí se cierra la sesión")
    void perfilYCerrarSesion() throws IOException {
        for (String correo : List.of("general@selenium.test", "admin@selenium.test", "secretario@selenium.test",
                "rector@selenium.test", "graduado@selenium.test")) {
            entrar(correo);
            assertThat(driver.findElements(By.cssSelector("a[href$='/logout']"))).isEmpty();
            abrir("/perfil");
            assertThat(driver.getPageSource()).contains(correo);
            assertThat(driver.findElements(By.id("btnCerrarSesion"))).hasSize(1);
        }
        captura("13_perfil");
        driver.findElement(By.id("btnCerrarSesion")).click();
        wait.until(ExpectedConditions.urlContains("/login"));
        abrir("/mi-portal");
        assertThat(ruta()).doesNotStartWith("/mi-portal");
        registrar("PERFIL", "Perfil en los cinco roles y cierre de sesión único");
    }

    void entrarCon(String correo, String clave) {
        abrir("/login");
        driver.findElement(By.id("correo")).sendKeys(correo);
        driver.findElement(By.id("password")).sendKeys(clave);
        driver.findElement(By.cssSelector("#loginForm [type=submit]")).click();
        wait.until(d -> !d.getCurrentUrl().endsWith("/login"));
    }

    @Test
    @Order(14)
    @DisplayName("ROLES: el Administrador General registra una universidad con su Administrador Local")
    void universidadConAdministradorLocal() throws IOException {
        entrar("general@selenium.test");
        abrir("/universidades");
        driver.findElement(By.xpath("//button[contains(.,'Agregar Universidades')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("adminCorreo")));
        driver.findElement(By.id("nombre")).sendKeys("Universidad Selenium");
        new Select(driver.findElement(By.id("tipo"))).selectByValue("Privada");
        driver.findElement(By.id("direccion")).sendKeys("Panamá");
        driver.findElement(By.id("telefono")).sendKeys("200-0000");
        driver.findElement(By.id("correo")).sendKeys("info@selenium.test");
        driver.findElement(By.id("adminNombre")).sendKeys("Local Nuevo");
        driver.findElement(By.id("adminCorreo")).sendKeys("local.nuevo@selenium.test");
        driver.findElement(By.id("adminClave")).sendKeys("Inicial-2026");
        captura("14_universidad_con_admin_local");
        driver.findElement(By.xpath("//form[@id='formUniversidad']//button[@type='submit']")).click();
        aceptarAlertaSiHay();
        wait.until(d -> usuarioRepository.findAll().stream().anyMatch(u -> "local.nuevo@selenium.test".equals(u.getCorreo())));
        Usuario nuevo = usuarioRepository.findAll().stream()
                .filter(u -> "local.nuevo@selenium.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(nuevo.getRol()).isEqualTo("Administrador Local");
        assertThat(nuevo.isDebeCambiarClave()).isTrue();
        registrar("ROLES", "Universidad registrada con su Administrador Local");
    }

    @Test
    @Order(15)
    @DisplayName("CLAVE: la cuenta nueva cambia su contraseña en el primer inicio y puede verla al escribirla")
    void primerInicioYVerClave() throws IOException {
        Usuario u = new Usuario();
        u.setNombre("Cuenta Nueva");
        u.setCorreo("nueva@selenium.test");
        u.setRol("Secretario");
        u.setEstado("Activo");
        u.setUniversidad(utp);
        usuarioService.crearCuenta(u, "Inicial-2026", null, null);

        // En el login, «Mostrar» deja ver lo escrito
        abrir("/login");
        WebElement clave = driver.findElement(By.id("password"));
        clave.sendKeys("Inicial-2026");
        driver.findElement(By.cssSelector("#loginForm .ver-clave-boton")).click();
        assertThat(clave.getAttribute("type")).isEqualTo("text");
        captura("15_login_mostrar_clave");
        driver.findElement(By.cssSelector("#loginForm .ver-clave-boton")).click();
        assertThat(clave.getAttribute("type")).isEqualTo("password");
        driver.findElement(By.id("correo")).sendKeys("nueva@selenium.test");
        driver.findElement(By.cssSelector("#loginForm [type=submit]")).click();

        // Contraseña inicial: solo puede usar Perfil
        wait.until(ExpectedConditions.urlContains("/perfil"));
        abrir("/titulos");
        assertThat(ruta()).startsWith("/perfil");
        driver.findElement(By.id("actual")).sendKeys("Inicial-2026");
        driver.findElement(By.id("nueva")).sendKeys("Mi-Clave-2026");
        driver.findElement(By.id("confirmacion")).sendKeys("Mi-Clave-2026");
        assertThat(driver.findElements(By.cssSelector("#formClave .ver-clave-boton"))).hasSize(3);
        driver.findElements(By.cssSelector("#formClave .ver-clave-boton")).get(1).click();
        assertThat(driver.findElement(By.id("nueva")).getAttribute("type")).isEqualTo("text");
        captura("15_perfil_cambiar_clave");
        driver.findElement(By.cssSelector("#formClave button[type=submit]")).click();
        wait.until(d -> !usuarioRepository.findAll().stream()
                .filter(x -> "nueva@selenium.test".equals(x.getCorreo())).findFirst().orElseThrow().isDebeCambiarClave());
        abrir("/titulos");
        assertThat(ruta()).startsWith("/titulos");
        registrar("CLAVE", "Cambio obligatorio en el primer inicio y botón Mostrar/Ocultar");
    }

    @Test
    @Order(16)
    @DisplayName("FACULTAD: el Administrador Local crea una facultad y su Rector en el mismo formulario")
    void facultadConRectorNuevo() throws IOException {
        entrar("admin@selenium.test");
        abrir("/universidades");
        // Mi universidad: no hay selector de universidad, la facultad queda en la del Administrador Local
        driver.findElement(By.xpath("//button[contains(.,'Agregar Facultad')]")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("nombreFacultad")));
        driver.findElement(By.id("nombreFacultad")).sendKeys("Facultad de Ciencias");
        new Select(driver.findElement(By.id("rectorFacultad"))).selectByValue("nuevo");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("rectorNombre")));
        driver.findElement(By.id("rectorNombre")).sendKeys("Rector Ciencias");
        driver.findElement(By.id("rectorCorreo")).sendKeys("rector.ciencias@selenium.test");
        driver.findElement(By.id("rectorClave")).sendKeys("Inicial-2026");
        captura("16_facultad_rector_nuevo");
        driver.findElement(By.xpath("//form[@id='formFacultad']//button[@type='submit']")).click();
        wait.until(d -> facultadRepository.findAll().stream().anyMatch(f -> "Facultad de Ciencias".equals(f.getNombre())));
        Facultad f = facultadRepository.findAll().stream()
                .filter(x -> "Facultad de Ciencias".equals(x.getNombre())).findFirst().orElseThrow();
        assertThat(f.getRector().getCorreo()).isEqualTo("rector.ciencias@selenium.test");
        assertThat(f.getRector().getRol()).isEqualTo("Rector");
        registrar("FACULTAD", "Facultad con Rector creado en el mismo formulario");
    }

    @Test
    @Order(17)
    @DisplayName("TITULAR: el Secretario titula a los graduados sin título sin duplicar")
    void titularGraduadosSinTitulo() throws IOException {
        Graduado nuevo = graduado("Luis Sin Titulo", "8-3000-77");
        long antes = tituloRepository.count();
        entrar("secretario@selenium.test");
        abrir("/titulos");
        WebElement boton = driver.findElement(By.id("btnTitularTodos"));
        assertThat(boton.getText()).contains("(1)");
        captura("17_titular_boton");
        boton.click();
        aceptarAlertaSiHay();
        wait.until(d -> tituloRepository.count() == antes + 1);
        Titulo t = tituloRepository.findAll().stream()
                .filter(x -> x.getGraduado().getIdGraduado().equals(nuevo.getIdGraduado())).findFirst().orElseThrow();
        assertThat(t.getEstado()).isEqualTo("Pendiente");
        // El mensaje aparece al volver de la acción (no se recarga la página: se perdería)
        assertThat(wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("mensajeTitulos"))).getText())
                .contains("Se crearon 1");
        assertThat(driver.findElement(By.id("btnTitularTodos")).isEnabled()).isFalse(); // nadie más sin título
        captura("17_titular_resultado");
        registrar("TITULAR", "Titulación masiva sin duplicados");
    }

    @Test
    @Order(18)
    @DisplayName("CARGA: la carga masiva muestra la vista previa y solo importa al confirmar")
    void cargaMasivaConVistaPrevia() throws IOException {
        Path csv = Files.createTempFile("graduados", ".csv");
        Files.writeString(csv, "documento,nombre,universidad,carrera,fecha_graduacion\n"
                + "8-4000-11,Rosa Importada," + utp.getNombre() + ",Ingeniería de Software,2025-12-15\n"
                + "8-4000-12,Fila Mala," + utp.getNombre() + ",Carrera Que No Existe,2025-12-15\n", StandardCharsets.UTF_8);
        entrar("secretario@selenium.test");
        abrir("/graduados/carga-masiva");
        driver.findElement(By.id("archivo")).sendKeys(csv.toAbsolutePath().toString());
        driver.findElement(By.id("btnCargar")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tablaPrevia")));
        assertThat(driver.findElement(By.id("tablaPrevia")).getText()).contains("Rosa Importada").doesNotContain("Fila Mala");
        assertThat(driver.findElement(By.id("tablaErrores")).getText()).contains("Carrera Que No Existe");
        assertThat(graduadoRepository.findByDocumento("8-4000-11")).isEmpty(); // aún no se guardó
        captura("18_carga_vista_previa");
        driver.findElement(By.id("btnConfirmar")).click();
        aceptarAlertaSiHay();
        wait.until(d -> graduadoRepository.findByDocumento("8-4000-11").isPresent());
        assertThat(graduadoRepository.findByDocumento("8-4000-12")).isEmpty();
        Files.deleteIfExists(csv);
        registrar("CARGA", "Vista previa antes de importar y filas inválidas rechazadas");
    }

    @Test
    @Order(19)
    @DisplayName("FRONTEND: el footer queda al final y el graduado tiene Perfil en la barra")
    void footerYNavegacionDelGraduado() throws IOException {
        entrar("secretario@selenium.test");
        abrir("/home"); // pantalla con poco contenido
        Number hueco = (Number) ((JavascriptExecutor) driver).executeScript(
                "const f = document.querySelector('footer').getBoundingClientRect();"
                        + "return Math.round(window.innerHeight - f.bottom);");
        assertThat(hueco.intValue()).as("espacio debajo del footer").isLessThanOrEqualTo(1);

        entrar("graduado@selenium.test");
        abrir("/mi-portal");
        assertThat(driver.findElements(By.cssSelector("header nav a[href$='/perfil']"))).hasSize(1);
        assertThat(driver.findElements(By.cssSelector(".mp-salir"))).isEmpty();
        Number huecoPortal = (Number) ((JavascriptExecutor) driver).executeScript(
                "const f = document.querySelector('footer').getBoundingClientRect();"
                        + "return Math.round(window.innerHeight - f.bottom);");
        assertThat(huecoPortal.intValue()).isLessThanOrEqualTo(1);
        captura("19_portal_graduado_nav");
        registrar("FRONTEND", "Footer al final y Perfil del graduado en la barra");
    }

    @Test
    @Order(20)
    @DisplayName("AISLAMIENTO: el Rector de otra universidad no ve los títulos de esta")
    void aislamientoEntreUniversidades() throws IOException {
        Universidad otra = new Universidad();
        otra.setNombre("Otra Universidad Selenium");
        otra.setTipo("Privada");
        otra.setEstado("Activa");
        otra = universidadRepository.save(otra);
        Usuario r = new Usuario();
        r.setNombre("Rector Otra");
        r.setCorreo("rector.otra@selenium.test");
        r.setPassword(CLAVE);
        r.setRol("Rector");
        r.setEstado("Activo");
        r.setUniversidad(otra);
        usuarioService.guardar(r);

        entrar("rector.otra@selenium.test");
        abrir("/titulos");
        assertThat(driver.getPageSource()).doesNotContain(firmado.getCodigo_verificacion())
                .doesNotContain(pendiente.getCodigo_verificacion());
        captura("20_aislamiento_rector_otra");
        registrar("AISLAMIENTO", "Cada universidad solo ve sus títulos");
    }

    void revisar(String ruta, List<String> problemas) {
        abrir(ruta);
        if (driver.getTitle() == null || driver.getTitle().isBlank()) problemas.add(ruta + " sin <title>");
        String lang = driver.findElement(By.tagName("html")).getAttribute("lang");
        if (lang == null || lang.isBlank()) problemas.add(ruta + " sin lang");
        Object sinEtiqueta = ((JavascriptExecutor) driver).executeScript(
                "return [...document.querySelectorAll('input:not([type=hidden]):not([type=submit]),select,textarea')]"
                        + ".filter(e => e.offsetParent !== null)"
                        + ".filter(e => !(e.id && document.querySelector('label[for=\"'+e.id+'\"]')) && !e.closest('label')"
                        + " && !e.getAttribute('aria-label') && !e.getAttribute('placeholder')).length;");
        long n = ((Number) sinEtiqueta).longValue();
        if (n > 0) problemas.add(ruta + ": " + n + " campo(s) visibles sin etiqueta");
    }

    // ================================================================ resumen

    static long p95(List<Long> v) {
        long[] a = v.stream().mapToLong(Long::longValue).sorted().toArray();
        return a[Math.max(0, (int) Math.ceil(0.95 * a.length) - 1)];
    }

    @AfterAll
    static void resumen() throws IOException {
        StringBuilder sb = new StringBuilder();
        String raya = "=".repeat(90) + System.lineSeparator();
        sb.append(raya).append(" Selenium - Pruebas de calidad del Caso 9 (Chrome)").append(System.lineSeparator())
                .append(" ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(System.lineSeparator()).append(raya);
        sb.append(System.lineSeparator()).append("--- Flujos de usuario (correccion funcional) ---").append(System.lineSeparator());
        RESULTADOS.forEach((k, v) -> sb.append(String.format("  [%s] %s%n", v.equals("OK") ? "OK" : "!!", k + (v.equals("OK") ? "" : " -> " + v))));
        sb.append(System.lineSeparator()).append("--- Tiempo de carga en el navegador (ms, 5 cargas) ---").append(System.lineSeparator());
        sb.append(String.format("  %-28s %8s %8s %8s  %s%n", "Pantalla", "p50", "p95", "max", "meta"));
        int cumplen = 0;
        for (Map.Entry<String, List<Long>> e : CARGAS.entrySet()) {
            long[] a = e.getValue().stream().mapToLong(Long::longValue).sorted().toArray();
            long p95 = p95(e.getValue());
            if (p95 < META_CARGA_MS) cumplen++;
            sb.append(String.format("  %-28s %8d %8d %8d  <%d %s%n", e.getKey(), a[a.length / 2], p95, a[a.length - 1],
                    META_CARGA_MS, p95 < META_CARGA_MS ? "OK" : "NO CUMPLE"));
        }
        long ok = RESULTADOS.values().stream().filter("OK"::equals).count();
        sb.append(System.lineSeparator()).append(raya)
                .append(String.format(" Flujos OK: %d/%d    Pantallas bajo la meta: %d/%d%n", ok, RESULTADOS.size(), cumplen, CARGAS.size()))
                .append(" Capturas de evidencia en target/selenium/capturas").append(System.lineSeparator()).append(raya);
        Files.writeString(SALIDA.resolve("resultado_selenium.txt"), sb.toString(), StandardCharsets.UTF_8);
        System.out.println(sb);
    }
}
