package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.proyecto.auditoria.Auditoria;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Universidad;

/**
 * Cinco roles y flujo del título: el Secretario prepara, el Rector firma o devuelve,
 * el Administrador Local supervisa y el Administrador General administra la plataforma.
 */
class RolesYFlujoTest extends PruebaPortalBase {

    private static String firmaBase64() throws Exception {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
    }

    private Titulo crearComoSecretario(String estadoEnviado) throws Exception {
        long antes = tituloRepository.count();
        mvc.perform(post("/titulos").session(sesion(secretario))
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Ingeniería de Software")
                        .param("fecha_emision", "2026-01-15")
                        .param("estado", estadoEnviado))
                .andExpect(redirectedUrl("/titulos"));
        assertThat(tituloRepository.count()).isEqualTo(antes + 1);
        return tituloRepository.findAll().stream().filter(t -> "2026-01-15".equals(t.getFecha_emision()))
                .findFirst().orElseThrow();
    }

    // ------------------------------------------------------------ permisos por rol

    @Test
    @DisplayName("Cada rol solo entra a sus pantallas")
    void matrizDePermisos() throws Exception {
        // Administrador General: universidades, usuarios, estadísticas y auditoría; no registros académicos
        MockHttpSession ag = sesion(adminGeneral);
        mvc.perform(get("/universidades").session(ag)).andExpect(status().isOk());
        mvc.perform(get("/estadisticas").session(ag)).andExpect(status().isOk());
        mvc.perform(get("/auditoria").session(ag)).andExpect(status().isOk());
        mvc.perform(get("/titulos").session(ag)).andExpect(status().isForbidden());
        mvc.perform(get("/graduados").session(ag)).andExpect(status().isForbidden());
        mvc.perform(get("/carreras").session(ag)).andExpect(status().isForbidden());

        // Administrador Local: su universidad (con facultades y carreras), usuarios, estadísticas propias,
        // auditoría y consulta de títulos; no graduados
        MockHttpSession al = sesion(admin);
        mvc.perform(get("/universidades").session(al)).andExpect(status().isOk())
                .andExpect(view().name("mi_universidad"));
        // Las rutas anteriores de facultades y carreras solo redirigen a Mi universidad
        mvc.perform(get("/carreras").session(al)).andExpect(redirectedUrl("/universidades"));
        mvc.perform(get("/facultades").session(al)).andExpect(redirectedUrl("/universidades"));
        mvc.perform(get("/usuarios").session(al)).andExpect(status().isOk());
        mvc.perform(get("/titulos").session(al)).andExpect(status().isOk());
        mvc.perform(get("/graduados").session(al)).andExpect(status().isForbidden());
        mvc.perform(get("/graduados/carga-masiva").session(al)).andExpect(status().isForbidden());
        mvc.perform(get("/estadisticas").session(al)).andExpect(status().isOk())
                .andExpect(view().name("estadisticas_local"));

        // Secretario: graduados y títulos; no usuarios, catálogos ni auditoría
        MockHttpSession sec = sesion(secretario);
        mvc.perform(get("/graduados").session(sec)).andExpect(status().isOk());
        mvc.perform(get("/titulos").session(sec)).andExpect(status().isOk());
        mvc.perform(get("/usuarios").session(sec)).andExpect(status().isForbidden());
        mvc.perform(get("/carreras").session(sec)).andExpect(status().isForbidden());
        mvc.perform(get("/auditoria").session(sec)).andExpect(status().isForbidden());

        // Rector: solo títulos
        MockHttpSession r = sesion(rector);
        mvc.perform(get("/titulos").session(r)).andExpect(status().isOk());
        mvc.perform(get("/graduados").session(r)).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios").session(r)).andExpect(status().isForbidden());
        mvc.perform(get("/carreras").session(r)).andExpect(status().isForbidden());

        // Perfil: todos
        for (MockHttpSession s : List.of(ag, al, sec, r)) {
            mvc.perform(get("/perfil").session(s)).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Solo el Secretario crea títulos; el Administrador Local y el Rector no")
    void soloSecretarioCreaTitulos() throws Exception {
        for (MockHttpSession s : List.of(sesion(admin), sesion(rector), sesion(adminGeneral))) {
            mvc.perform(post("/titulos").session(s)
                            .param("idGraduado", cristina.getIdGraduado().toString())
                            .param("idUniversidad", utp.getIdUniversidad().toString())
                            .param("carrera", "X").param("fecha_emision", "2026-01-01"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post("/titulos/firmar").session(sesion(secretario))
                        .param("idTitulo", pendiente.getIdTitulo().toString()).param("firmaBase64", firmaBase64()))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------ flujo del título

    @Test
    @DisplayName("Un título nuevo queda Pendiente aunque se envíe «Firmado» (solo el Rector firma)")
    void tituloNuevoQuedaPendiente() throws Exception {
        Titulo t = crearComoSecretario("Firmado");
        assertThat(t.getEstado()).isEqualTo("Pendiente");
        assertThat(t.getFirma()).isNull();
        mvc.perform(get("/api/publico/titulos/" + t.getCodigo_verificacion()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.resultado")
                        .value("NO_VALIDO"));
    }

    @Test
    @DisplayName("El Rector devuelve con motivo, el Secretario corrige y reenvía, y el Rector firma")
    void devolverCorregirYFirmar() throws Exception {
        Titulo t = crearComoSecretario("Pendiente");

        // Sin motivo no se puede devolver
        mvc.perform(post("/titulos/devolver").session(sesion(rector)).param("idTitulo", t.getIdTitulo().toString()))
                .andExpect(flash().attributeExists("error"));
        assertThat(tituloRepository.findById(t.getIdTitulo()).orElseThrow().getEstado()).isEqualTo("Pendiente");

        mvc.perform(post("/titulos/devolver").session(sesion(rector)).param("idTitulo", t.getIdTitulo().toString())
                        .param("motivo", "La carrera debe ser Ingeniería en Sistemas"))
                .andExpect(flash().attributeExists("mensaje"));
        Titulo devuelto = tituloRepository.findById(t.getIdTitulo()).orElseThrow();
        assertThat(devuelto.getEstado()).isEqualTo("Devuelto");
        assertThat(devuelto.getMotivoDevolucion()).contains("Ingeniería en Sistemas");

        // Devuelto: el Rector no lo puede firmar hasta que se corrija
        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", t.getIdTitulo().toString()).param("firmaBase64", firmaBase64()))
                .andExpect(flash().attributeExists("error"));

        // El Secretario corrige: vuelve a Pendiente y se borra el motivo
        mvc.perform(post("/titulos/editar").session(sesion(secretario))
                        .param("idTitulo", t.getIdTitulo().toString())
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Ingeniería en Sistemas")
                        .param("fecha_emision", "2026-01-15")
                        .param("estado", "Pendiente"))
                .andExpect(flash().attributeExists("mensaje"));
        Titulo corregido = tituloRepository.findById(t.getIdTitulo()).orElseThrow();
        assertThat(corregido.getEstado()).isEqualTo("Pendiente");
        assertThat(corregido.getCarrera()).isEqualTo("Ingeniería en Sistemas");
        assertThat(corregido.getMotivoDevolucion()).isNull();

        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", t.getIdTitulo().toString()).param("firmaBase64", firmaBase64()))
                .andExpect(flash().attributeExists("mensaje"));
        assertThat(tituloRepository.findById(t.getIdTitulo()).orElseThrow().getEstado()).isEqualTo("Firmado");

        List<Accion> acciones = auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(
                "Título", t.getIdTitulo()).stream().map(Auditoria::getAccion).toList();
        assertThat(acciones).containsSubsequence(Accion.CREAR, Accion.DEVOLVER, Accion.MODIFICAR, Accion.FIRMAR);
    }

    @Test
    @DisplayName("Vista previa: PDF con marca BORRADOR para Secretario y Rector, sin guardarse")
    void vistaPrevia() throws Exception {
        for (MockHttpSession s : List.of(sesion(secretario), sesion(rector))) {
            byte[] pdf = mvc.perform(get("/titulos/" + pendiente.getIdTitulo() + "/vista-previa").session(s))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            try (PDDocument doc = Loader.loadPDF(pdf)) {
                assertThat(doc.getDocumentInformation().getTitle()).startsWith("BORRADOR");
                assertThat(doc.getSignatureDictionaries()).isEmpty();
            }
        }
        assertThat(tituloPdfRepository.existsById(pendiente.getIdTitulo())).isFalse();
        mvc.perform(get("/titulos/" + pendiente.getIdTitulo() + "/vista-previa").session(sesion(admin)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El PDF emitido declara PDF/A-2B: XMP, perfil sRGB y fuente incrustada")
    void pdfA() throws Exception {
        byte[] pdf = mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(rector)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String xmp = new String(doc.getDocumentCatalog().getMetadata().toByteArray(), StandardCharsets.UTF_8);
            assertThat(xmp).contains("<pdfaid:part>2</pdfaid:part>").contains("<pdfaid:conformance>B</pdfaid:conformance>");
            assertThat(doc.getDocumentCatalog().getOutputIntents()).isNotEmpty();
            for (var nombre : doc.getPage(0).getResources().getFontNames()) {
                PDFont f = doc.getPage(0).getResources().getFont(nombre);
                assertThat(f.isEmbedded()).as("fuente %s incrustada", f.getName()).isTrue();
            }
        }
    }

    // ------------------------------------------------------------ Administrador General

    @Test
    @DisplayName("Registrar una universidad crea su primer Administrador Local, que debe cambiar su contraseña")
    void universidadConAdministradorLocal() throws Exception {
        mvc.perform(post("/universidades").session(sesion(adminGeneral))
                        .param("nombre", "Universidad de Panamá").param("tipo", "Pública")
                        .param("direccion", "Panamá").param("telefono", "523-5000").param("correo", "info@up.ac.pa")
                        .param("estado", "Activa")
                        .param("adminNombre", "Ana Local").param("adminCorreo", "ana.local@up.test")
                        .param("adminClave", "Clave-Inicial-1"))
                .andExpect(redirectedUrl("/universidades"));
        Universidad up = universidadRepository.findAll().stream()
                .filter(u -> "Universidad de Panamá".equals(u.getNombre())).findFirst().orElseThrow();
        var ana = usuarioRepository.findAll().stream()
                .filter(u -> "ana.local@up.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(ana.getRol()).isEqualTo("Administrador Local");
        assertThat(ana.getUniversidad().getIdUniversidad()).isEqualTo(up.getIdUniversidad());
        assertThat(ana.isDebeCambiarClave()).isTrue();

        // Sin datos del Administrador Local no se registra la universidad (misma transacción)
        mvc.perform(post("/universidades").session(sesion(adminGeneral))
                        .param("nombre", "Sin Admin").param("tipo", "Privada").param("estado", "Activa"))
                .andExpect(flash().attributeExists("error"));
        assertThat(universidadRepository.findAll()).noneMatch(u -> "Sin Admin".equals(u.getNombre()));
    }

    @Test
    @DisplayName("Estadísticas del Administrador General: totales por universidad, sin nada de títulos")
    void estadisticasGenerales() throws Exception {
        Map<String, Object> modelo = mvc.perform(get("/estadisticas").session(sesion(adminGeneral)))
                .andExpect(status().isOk()).andExpect(view().name("estadisticas"))
                .andReturn().getModelAndView().getModel();
        List<?> filas = (List<?>) modelo.get("filas");
        assertThat(filas).hasSize(1);
        assertThat(modelo.get("total").toString()).contains("facultades=").doesNotContain("itulo");
        assertThat(filas.get(0).toString()).doesNotContain("itulo");
        assertThat(modelo).doesNotContainKeys("estados", "titulosPorEstado", "totalTitulos");
    }

    @Test
    @DisplayName("Estadísticas del Administrador Local: cifras de su universidad y emisión de títulos")
    @SuppressWarnings("unchecked")
    void estadisticasDeMiUniversidad() throws Exception {
        Map<String, Object> modelo = mvc.perform(get("/estadisticas").session(sesion(admin)))
                .andExpect(status().isOk()).andExpect(view().name("estadisticas_local"))
                .andReturn().getModelAndView().getModel();
        assertThat(((Universidad) modelo.get("universidad")).getIdUniversidad()).isEqualTo(utp.getIdUniversidad());
        assertThat(modelo.get("totalTitulos")).isEqualTo(3);
        Map<String, Long> porEstado = (Map<String, Long>) modelo.get("titulosPorEstado");
        assertThat(porEstado).containsEntry("Firmado", 1L).containsEntry("Pendiente", 1L).containsEntry("Anulado", 1L);
        assertThat(modelo).containsKeys("titulosPorCarrera", "titulosPorAnio", "titulosVigentes", "titulosEnProceso");
    }

    @Test
    @DisplayName("Auditoría: el Administrador Local solo ve las operaciones de su universidad")
    @SuppressWarnings("unchecked")
    void auditoriaPorUniversidad() throws Exception {
        Universidad otra = new Universidad();
        otra.setNombre("Otra");
        otra.setTipo("Privada");
        otra.setEstado("Activa");
        otra = universidadRepository.save(otra);
        Auditoria ajena = new Auditoria();
        ajena.setFecha(java.time.LocalDateTime.now());
        ajena.setAccion(Accion.CREAR);
        ajena.setEntidad("Título");
        ajena.setDetalle("Operación de otra universidad");
        ajena.setIdUniversidad(otra.getIdUniversidad());
        auditoriaRepository.save(ajena);

        crearComoSecretario("Pendiente"); // operación de la UTP

        List<Auditoria> delLocal = (List<Auditoria>) mvc.perform(get("/auditoria").session(sesion(admin)))
                .andReturn().getModelAndView().getModel().get("registros");
        assertThat(delLocal).isNotEmpty().allMatch(a -> utp.getIdUniversidad().equals(a.getIdUniversidad()));

        List<Auditoria> delGeneral = (List<Auditoria>) mvc.perform(get("/auditoria").session(sesion(adminGeneral)))
                .andReturn().getModelAndView().getModel().get("registros");
        assertThat(delGeneral).anyMatch(a -> "Operación de otra universidad".equals(a.getDetalle()));
    }

    // ------------------------------------------------------------ facultad con rector nuevo

    @Test
    @DisplayName("Facultad: se puede crear su Rector en el mismo formulario")
    void facultadConRectorNuevo() throws Exception {
        mvc.perform(post("/facultades").session(sesion(admin))
                        .param("nombre", "Facultad de Ciencias").param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", "nuevo").param("rectorNombre", "Marta Rectora")
                        .param("rectorCorreo", "marta@prueba.test").param("rectorClave", "Inicial-2026"))
                .andExpect(redirectedUrl("/universidades"))
                .andExpect(flash().attributeExists("mensaje"));

        var marta = usuarioRepository.findAll().stream()
                .filter(u -> "marta@prueba.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(marta.getRol()).isEqualTo("Rector");
        assertThat(marta.getUniversidad().getIdUniversidad()).isEqualTo(utp.getIdUniversidad());
        assertThat(marta.getFacultad()).isEqualTo("Facultad de Ciencias");
        assertThat(marta.isDebeCambiarClave()).isTrue();
        var facultad = facultadRepository.findAll().stream()
                .filter(f -> "Facultad de Ciencias".equals(f.getNombre())).findFirst().orElseThrow();
        assertThat(facultad.getRector().getidUsuario()).isEqualTo(marta.getidUsuario());

        // Contraseña inválida: no queda ni la cuenta ni la facultad
        mvc.perform(post("/facultades").session(sesion(admin))
                        .param("nombre", "Facultad Fallida").param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", "nuevo").param("rectorNombre", "Otro")
                        .param("rectorCorreo", "otro.rector@prueba.test").param("rectorClave", "123"))
                .andExpect(flash().attributeExists("error"));
        assertThat(facultadRepository.findAll()).noneMatch(f -> "Facultad Fallida".equals(f.getNombre()));
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "otro.rector@prueba.test".equals(u.getCorreo()));
    }

    // ------------------------------------------------------------ titulación masiva

    @Test
    @DisplayName("Titular a todos: crea títulos Pendientes solo a quien no tiene uno y no duplica")
    void titularTodos() throws Exception {
        com.example.proyecto.entity.Graduado sinTitulo = new com.example.proyecto.entity.Graduado();
        sinTitulo.setNombre("Luis Sin Titulo");
        sinTitulo.setDocumento("8-500-1");
        sinTitulo.setCarrera("Ingeniería de Software");
        sinTitulo.setFecha_graduacion(java.time.LocalDate.of(2025, 12, 15));
        sinTitulo.setUniversidad(utp);
        sinTitulo = graduadoRepository.save(sinTitulo);
        long antes = tituloRepository.count();

        // Cristina ya tiene títulos vigentes: solo se titula a Luis
        assertThat(mvc.perform(get("/titulos").session(sesion(secretario))).andReturn()
                .getModelAndView().getModel().get("graduadosSinTitulo")).isEqualTo(1);
        mvc.perform(post("/titulos/titular-todos").session(sesion(secretario)))
                .andExpect(redirectedUrl("/titulos"))
                .andExpect(flash().attributeExists("mensaje"));
        assertThat(tituloRepository.count()).isEqualTo(antes + 1);
        Integer idLuis = sinTitulo.getIdGraduado();
        Titulo nuevo = tituloRepository.findAll().stream()
                .filter(t -> t.getGraduado().getIdGraduado().equals(idLuis)).findFirst().orElseThrow();
        assertThat(nuevo.getEstado()).isEqualTo("Pendiente");
        assertThat(nuevo.getCarrera()).isEqualTo("Ingeniería de Software");
        assertThat(nuevo.getCodigo_verificacion()).matches("[0-9A-F]{32}");

        // Segunda vez: no se duplica nada
        mvc.perform(post("/titulos/titular-todos").session(sesion(secretario)));
        assertThat(tituloRepository.count()).isEqualTo(antes + 1);

        // Un título anulado no cuenta: se puede volver a titular
        nuevo.setEstado("Anulado");
        tituloRepository.save(nuevo);
        mvc.perform(post("/titulos/titular-todos").session(sesion(secretario)));
        assertThat(tituloRepository.count()).isEqualTo(antes + 2);

        // Solo el Secretario
        for (MockHttpSession s : List.of(sesion(admin), sesion(rector))) {
            mvc.perform(post("/titulos/titular-todos").session(s)).andExpect(status().isForbidden());
        }
    }

    // ------------------------------------------------------------ defectos corregidos

    @Test
    @DisplayName("V07: borrar una universidad con datos no da error 500, avisa y la conserva")
    void borrarUniversidadConDatos() throws Exception {
        mvc.perform(get("/universidades/eliminar").session(sesion(adminGeneral)).param("id", utp.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/universidades"))
                .andExpect(flash().attributeExists("error"));
        assertThat(universidadRepository.existsById(utp.getIdUniversidad())).isTrue();
    }

    @Test
    @DisplayName("V01: el escape para JavaScript no deja comillas, etiquetas ni entidades HTML")
    void escapeJavaScript() {
        String ataque = "x');alert(1);//<script>&quot;\"";
        String seguro = com.example.proyecto.seguridad.Escape.js(ataque);
        assertThat(seguro).doesNotContain("'", "\"", "<", ">", "&", ";", "(");
        // Las letras con tilde se conservan; solo cambian los caracteres especiales
        assertThat(com.example.proyecto.seguridad.Escape.js("María José")).isEqualTo("María José");
        assertThat(com.example.proyecto.seguridad.Escape.js("O'Neil")).isEqualTo("O\\u0027Neil");
    }
}
