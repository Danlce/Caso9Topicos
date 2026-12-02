package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;

/**
 * Aislamiento entre universidades: el Administrador Local, el Secretario y el
 * Rector solo ven y modifican los datos de su universidad, también si escriben
 * la URL o el formulario a mano (validación en el servidor).
 */
class AlcanceUniversidadTest extends PruebaPortalBase {

    private Universidad otra;
    private Usuario rectorOtra;
    private Usuario adminOtra;
    private Graduado pedro;
    private Facultad facultadOtra;
    private Carrera carreraOtra;
    private Titulo tituloOtra;

    @BeforeEach
    void otraUniversidad() {
        otra = new Universidad();
        otra.setNombre("Universidad Autónoma de Chiriquí");
        otra.setTipo("Pública");
        otra.setEstado("Activa");
        otra = universidadRepository.save(otra);

        rectorOtra = cuenta("Rector Otra", "rector.otra@prueba.test", "Rector", otra);
        adminOtra = cuenta("Admin Otra", "admin.otra@prueba.test", "Administrador Local", otra);

        facultadOtra = new Facultad();
        facultadOtra.setNombre("Facultad de Economía");
        facultadOtra.setUniversidad(otra);
        facultadOtra.setRector(rectorOtra);
        facultadOtra = facultadRepository.save(facultadOtra);
        carreraOtra = new Carrera();
        carreraOtra.setNombre("Economía");
        carreraOtra.setEstado("Activa");
        carreraOtra.setFacultad(facultadOtra);
        carreraOtra = carreraRepository.save(carreraOtra);

        pedro = new Graduado();
        pedro.setNombre("Pedro Otro");
        pedro.setDocumento("4-555-1234");
        pedro.setCarrera("Economía");
        pedro.setFecha_graduacion(java.time.LocalDate.of(2025, 6, 1));
        pedro.setUniversidad(otra);
        pedro = graduadoRepository.save(pedro);

        tituloOtra = new Titulo();
        tituloOtra.setGraduado(pedro);
        tituloOtra.setUniversidad(otra);
        tituloOtra.setCarrera("Economía");
        tituloOtra.setFecha_emision("2025-06-10");
        tituloOtra.setEstado("Pendiente");
        tituloOtra.setCodigo_verificacion("ABCDEFABCDEFABCDEFABCDEFABCDEF12");
        tituloOtra = tituloRepository.save(tituloOtra);
    }

    private Usuario cuenta(String nombre, String correo, String rol, Universidad u) {
        Usuario r = new Usuario();
        r.setNombre(nombre);
        r.setCorreo(correo);
        r.setPassword(CLAVE);
        r.setRol(rol);
        r.setEstado("Activo");
        r.setUniversidad(u);
        return usuarioService.guardar(r);
    }

    @SuppressWarnings("unchecked")
    private <T> List<T> lista(String url, MockHttpSession s, String atributo) throws Exception {
        return (List<T>) mvc.perform(get(url).session(s)).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get(atributo);
    }

    private static String firmaBase64() throws Exception {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
    }

    // ---------------- Rector ----------------

    @Test
    @DisplayName("Rector: solo ve los títulos de su universidad")
    void rectorVeSoloSuUniversidad() throws Exception {
        List<Titulo> titulos = lista("/titulos", sesion(rector), "titulos");
        assertThat(titulos).isNotEmpty()
                .allMatch(t -> t.getUniversidad().getIdUniversidad().equals(utp.getIdUniversidad()));

        List<Titulo> delOtro = lista("/titulos", sesion(rectorOtra), "titulos");
        assertThat(delOtro).extracting(Titulo::getIdTitulo).containsExactly(tituloOtra.getIdTitulo());
    }

    @Test
    @DisplayName("Rector: no puede firmar un título de otra universidad")
    void rectorNoFirmaOtraUniversidad() throws Exception {
        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", tituloOtra.getIdTitulo().toString()).param("firmaBase64", firmaBase64()))
                .andExpect(redirectedUrl("/titulos"))
                .andExpect(flash().attributeExists("error"));

        Titulo t = tituloRepository.findById(tituloOtra.getIdTitulo()).orElseThrow();
        assertThat(t.getEstado()).isEqualTo("Pendiente");
        assertThat(t.getFirma()).isNull();
        assertThat(t.getRector()).isNull();
    }

    @Test
    @DisplayName("Rector: sí firma los títulos de su universidad")
    void rectorFirmaSuUniversidad() throws Exception {
        mvc.perform(post("/titulos/firmar").session(sesion(rectorOtra))
                        .param("idTitulo", tituloOtra.getIdTitulo().toString()).param("firmaBase64", firmaBase64()))
                .andExpect(flash().attributeExists("mensaje"));
        assertThat(tituloRepository.findById(tituloOtra.getIdTitulo()).orElseThrow().getEstado()).isEqualTo("Firmado");
    }

    @Test
    @DisplayName("PDF de un título de otra universidad: 404 (no se revela que existe)")
    void pdfDeOtraUniversidad() throws Exception {
        mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(rectorOtra)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(adminOtra)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/titulos/" + firmado.getIdTitulo() + "/pdf").session(sesion(secretario)))
                .andExpect(status().isOk());
    }

    // ---------------- Cuentas por universidad ----------------

    @Test
    @DisplayName("Administrador Local: las cuentas que crea quedan en su universidad aunque el formulario indique otra")
    void adminLocalCreaEnSuUniversidad() throws Exception {
        mvc.perform(post("/usuarios").session(sesion(admin))
                        .param("nombre", "Nuevo Secretario").param("correo", "nuevo.sec@prueba.test")
                        .param("rol", "Secretario").param("estado", "Activo").param("password", "Clave-Nueva-1")
                        .param("id_universidad", otra.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/usuarios"));
        Usuario creado = usuarioRepository.findAll().stream()
                .filter(u -> "nuevo.sec@prueba.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(creado.getUniversidad().getIdUniversidad()).isEqualTo(utp.getIdUniversidad());
        assertThat(creado.getFacultad()).isNull();
    }

    @Test
    @DisplayName("Administrador Local: no crea cuentas de Graduado para graduados de otra universidad")
    void adminLocalNoVinculaGraduadoAjeno() throws Exception {
        mvc.perform(post("/usuarios").session(sesion(admin))
                        .param("nombre", "Pedro").param("correo", "pedro@prueba.test")
                        .param("rol", "Graduado").param("estado", "Activo")
                        .param("documentoGraduado", "4-555-1234"))
                .andExpect(flash().attributeExists("errorUsuario"));
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "pedro@prueba.test".equals(u.getCorreo()));
    }

    @Test
    @DisplayName("Administrador General: un Administrador Local nuevo exige universidad")
    void adminLocalExigeUniversidad() throws Exception {
        mvc.perform(post("/usuarios").session(sesion(adminGeneral))
                        .param("nombre", "Sin Universidad").param("correo", "sinuni@prueba.test")
                        .param("rol", "Administrador Local").param("estado", "Activo"))
                .andExpect(flash().attributeExists("errorUsuario"));
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "sinuni@prueba.test".equals(u.getCorreo()));

        mvc.perform(post("/usuarios").session(sesion(adminGeneral))
                        .param("nombre", "Con Universidad").param("correo", "conuni@prueba.test")
                        .param("rol", "Administrador Local").param("estado", "Activo").param("password", "Clave-Nueva-1")
                        .param("id_universidad", otra.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/usuarios"));
        Usuario creado = usuarioRepository.findAll().stream()
                .filter(u -> "conuni@prueba.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(creado.getUniversidad().getIdUniversidad()).isEqualTo(otra.getIdUniversidad());
    }

    @Test
    @DisplayName("Administrador Local: no edita ni elimina cuentas de otra universidad")
    void adminLocalNoTocaCuentasAjenas() throws Exception {
        mvc.perform(post("/usuarios/editar").session(sesion(admin))
                        .param("idUsuario", rectorOtra.getidUsuario().toString()).param("nombre", "Cambiado")
                        .param("correo", "rector.otra@prueba.test").param("rol", "Rector").param("estado", "Inactivo"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/usuarios/eliminar").session(sesion(admin)).param("id", rectorOtra.getidUsuario().toString()))
                .andExpect(status().isForbidden());
        assertThat(usuarioRepository.findById(rectorOtra.getidUsuario()).orElseThrow().getNombre()).isEqualTo("Rector Otra");
    }

    // ---------------- Ver solo lo propio ----------------

    @Test
    @DisplayName("Secretario: solo ve títulos y graduados de su universidad")
    void secretarioVeSoloSuUniversidad() throws Exception {
        MockHttpSession s = sesion(secretario);
        Integer suya = utp.getIdUniversidad();
        assertThat(this.<Titulo>lista("/titulos", s, "titulos")).isNotEmpty()
                .allMatch(t -> t.getUniversidad().getIdUniversidad().equals(suya));
        assertThat(this.<Graduado>lista("/titulos", s, "graduados")).extracting(Graduado::getNombre)
                .containsExactly("Cristina Jordán");
        assertThat(this.<Graduado>lista("/graduados", s, "graduados")).extracting(Graduado::getNombre)
                .containsExactly("Cristina Jordán");
    }

    @Test
    @DisplayName("Administrador Local: solo ve su universidad, sus facultades, carreras y usuarios")
    void adminLocalVeSoloSuUniversidad() throws Exception {
        MockHttpSession s = sesion(admin);
        Integer suya = utp.getIdUniversidad();
        assertThat(this.<Universidad>lista("/universidades", s, "universidades"))
                .extracting(Universidad::getIdUniversidad).containsExactly(suya);
        assertThat(this.<Carrera>lista("/universidades", s, "carreras")).extracting(Carrera::getNombre)
                .containsExactly("Ingeniería de Software");
        assertThat(this.<Facultad>lista("/universidades", s, "facultades")).extracting(Facultad::getNombre)
                .containsExactly("Facultad de Sistemas");
        assertThat(this.<Usuario>lista("/usuarios", s, "usuarios")).isNotEmpty()
                .allMatch(u -> u.getUniversidad() != null && u.getUniversidad().getIdUniversidad().equals(suya));
        assertThat(this.<Titulo>lista("/titulos", s, "titulos"))
                .allMatch(t -> t.getUniversidad().getIdUniversidad().equals(suya));
    }

    @Test
    @DisplayName("Administrador General: ve todas las universidades y solo las cuentas de administración")
    void adminGeneralVeUniversidades() throws Exception {
        MockHttpSession s = sesion(adminGeneral);
        assertThat(this.<Universidad>lista("/universidades", s, "universidades")).hasSize(2);
        assertThat(this.<Usuario>lista("/usuarios", s, "usuarios"))
                .extracting(Usuario::getRol).containsOnly("Administrador General", "Administrador Local");
    }

    // ---------------- Modificar solo lo propio ----------------

    @Test
    @DisplayName("Secretario: no modifica graduados de otra universidad ni los crea allí")
    void secretarioNoTocaGraduadosAjenos() throws Exception {
        MockHttpSession s = sesion(secretario);
        mvc.perform(post("/graduados/editar").session(s)
                        .param("idGraduado", pedro.getIdGraduado().toString()).param("documento", "4-555-1234")
                        .param("nombre", "Cambiado").param("carrera", "Economía")
                        .param("idUniversidad", otra.getIdUniversidad().toString())
                        .param("fecha_graduacion", "2025-06-01"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/graduados/eliminar").session(s).param("id", pedro.getIdGraduado().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/graduados").session(s)
                        .param("documento", "4-777-0001").param("nombre", "Intruso").param("carrera", "Economía")
                        .param("fecha_graduacion", "2025-06-01")
                        .param("idUniversidad", otra.getIdUniversidad().toString()))
                .andExpect(status().isForbidden());

        assertThat(graduadoRepository.findById(pedro.getIdGraduado()).orElseThrow().getNombre()).isEqualTo("Pedro Otro");
        assertThat(graduadoRepository.findByDocumento("4-777-0001")).isEmpty();
    }

    @Test
    @DisplayName("Secretario: sí registra graduados en su universidad")
    void secretarioRegistraEnSuUniversidad() throws Exception {
        mvc.perform(post("/graduados").session(sesion(secretario))
                        .param("documento", "8-777-0002").param("nombre", "Nueva Graduada")
                        .param("carrera", "Ingeniería de Software").param("fecha_graduacion", "2025-12-15")
                        .param("idUniversidad", utp.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/graduados"));
        assertThat(graduadoRepository.findByDocumento("8-777-0002")).isPresent();
    }

    @Test
    @DisplayName("Secretario: no crea, edita ni elimina títulos de otra universidad")
    void secretarioNoTocaTitulosAjenos() throws Exception {
        MockHttpSession s = sesion(secretario);
        long antes = tituloRepository.count();
        mvc.perform(post("/titulos").session(s)
                        .param("idGraduado", pedro.getIdGraduado().toString())
                        .param("idUniversidad", otra.getIdUniversidad().toString())
                        .param("carrera", "Economía").param("fecha_emision", "2025-07-01"))
                .andExpect(flash().attributeExists("error"));
        // Tampoco puede emitir en su universidad un título para un graduado de otra
        mvc.perform(post("/titulos").session(s)
                        .param("idGraduado", pedro.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Economía").param("fecha_emision", "2025-07-01"))
                .andExpect(flash().attributeExists("error"));
        assertThat(tituloRepository.count()).isEqualTo(antes);

        mvc.perform(post("/titulos/editar").session(s)
                        .param("idTitulo", tituloOtra.getIdTitulo().toString())
                        .param("idGraduado", pedro.getIdGraduado().toString())
                        .param("idUniversidad", otra.getIdUniversidad().toString())
                        .param("carrera", "Economía").param("fecha_emision", "2025-06-10").param("estado", "Anulado"))
                .andExpect(flash().attributeExists("error"));
        mvc.perform(post("/titulos/eliminar").session(s).param("id", tituloOtra.getIdTitulo().toString()))
                .andExpect(flash().attributeExists("error"));

        assertThat(tituloRepository.findById(tituloOtra.getIdTitulo()).orElseThrow().getEstado()).isEqualTo("Pendiente");
    }

    @Test
    @DisplayName("Solo el Administrador General crea, edita o elimina universidades")
    void universidadesSoloAdminGeneral() throws Exception {
        MockHttpSession local = sesion(admin);
        mvc.perform(post("/universidades").session(local).param("nombre", "Nueva").param("tipo", "Privada")
                        .param("estado", "Activa"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/universidades/eliminar").session(local).param("id", otra.getIdUniversidad().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/universidades/editar").session(local).param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("nombre", "Cambiada").param("tipo", "Privada").param("direccion", "x")
                        .param("telefono", "1").param("correo", "a@b.c").param("estado", "Activa"))
                .andExpect(status().isForbidden());
        assertThat(universidadRepository.count()).isEqualTo(2);

        mvc.perform(post("/universidades/editar").session(sesion(adminGeneral))
                        .param("idUniversidad", otra.getIdUniversidad().toString())
                        .param("nombre", "UNACHI").param("tipo", "Pública").param("direccion", "David")
                        .param("telefono", "730-5300").param("correo", "info@unachi.ac.pa").param("estado", "Inactiva"))
                .andExpect(redirectedUrl("/universidades"));
        Universidad editada = universidadRepository.findById(otra.getIdUniversidad()).orElseThrow();
        assertThat(editada.getNombre()).isEqualTo("UNACHI");
        assertThat(editada.getEstado()).isEqualTo("Inactiva");
    }

    @Test
    @DisplayName("Administrador Local: Mi universidad muestra solo su universidad, con sus facultades y carreras")
    void miUniversidadSoloMuestraLaPropia() throws Exception {
        var modelo = mvc.perform(get("/universidades").session(sesion(adminOtra)))
                .andExpect(status().isOk()).andExpect(view().name("mi_universidad"))
                .andReturn().getModelAndView().getModel();
        assertThat(((Universidad) modelo.get("universidad")).getIdUniversidad()).isEqualTo(otra.getIdUniversidad());
        assertThat(this.<Facultad>lista("/universidades", sesion(adminOtra), "facultades"))
                .extracting(Facultad::getNombre).containsExactly("Facultad de Economía");
        assertThat(this.<Carrera>lista("/universidades", sesion(adminOtra), "carreras"))
                .extracting(Carrera::getNombre).containsExactly("Economía");
    }

    @Test
    @DisplayName("Administrador Local: crea la facultad en su universidad sin indicarla; con otra universidad se rechaza")
    void facultadSeCreaEnLaUniversidadPropia() throws Exception {
        mvc.perform(post("/facultades").session(sesion(adminOtra)).param("nombre", "Facultad de Derecho")
                        .param("idRector", rectorOtra.getidUsuario().toString()))
                .andExpect(redirectedUrl("/universidades"));
        Facultad nueva = facultadRepository.findAll().stream()
                .filter(f -> "Facultad de Derecho".equals(f.getNombre())).findFirst().orElseThrow();
        assertThat(nueva.getUniversidad().getIdUniversidad()).isEqualTo(otra.getIdUniversidad());

        mvc.perform(post("/facultades").session(sesion(adminOtra)).param("nombre", "Facultad Intrusa")
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rectorOtra.getidUsuario().toString()))
                .andExpect(status().isForbidden());
        assertThat(facultadRepository.findAll()).noneMatch(f -> "Facultad Intrusa".equals(f.getNombre()));
    }

    @Test
    @DisplayName("Estadísticas: el Administrador Local solo cuenta los datos de su universidad")
    @SuppressWarnings("unchecked")
    void estadisticasSoloDeSuUniversidad() throws Exception {
        long titulosUtp = tituloRepository.findAll().stream()
                .filter(t -> t.getUniversidad().getIdUniversidad().equals(utp.getIdUniversidad())).count();
        Map<String, Object> propias = mvc.perform(get("/estadisticas").session(sesion(admin)))
                .andExpect(status().isOk()).andExpect(view().name("estadisticas_local"))
                .andReturn().getModelAndView().getModel();
        assertThat(propias.get("totalTitulos")).isEqualTo((int) titulosUtp);
        assertThat(((Universidad) propias.get("universidad")).getIdUniversidad()).isEqualTo(utp.getIdUniversidad());

        Map<String, Object> deOtra = mvc.perform(get("/estadisticas").session(sesion(adminOtra)))
                .andExpect(status().isOk()).andReturn().getModelAndView().getModel();
        assertThat(deOtra.get("totalTitulos")).isEqualTo(1);
        assertThat((Map<String, Long>) deOtra.get("titulosPorEstado")).containsEntry("Pendiente", 1L);
        assertThat((Map<String, Long>) deOtra.get("titulosPorCarrera")).containsOnlyKeys("Economía");
        assertThat((Map<String, Long>) deOtra.get("titulosPorAnio")).containsOnlyKeys("2025");
        assertThat(deOtra.get("totalFacultades")).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador Local: no modifica facultades ni carreras de otra universidad")
    void adminLocalCatalogosAjenos() throws Exception {
        MockHttpSession s = sesion(admin);
        mvc.perform(post("/facultades").session(s).param("nombre", "Intrusa")
                        .param("idUniversidad", otra.getIdUniversidad().toString())
                        .param("idRector", rectorOtra.getidUsuario().toString()))
                .andExpect(status().isForbidden());
        // Su universidad, pero con el rector de otra
        mvc.perform(post("/facultades").session(s).param("nombre", "Intrusa")
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rectorOtra.getidUsuario().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/facultades/eliminar").session(s).param("id", facultadOtra.getIdFacultad().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/carreras").session(s).param("nombre", "Intrusa").param("duracionAnos", "4")
                        .param("grado", "Licenciatura").param("modalidad", "Presencial").param("estado", "Activa")
                        .param("idFacultad", facultadOtra.getIdFacultad().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/carreras/eliminar").session(s).param("id", carreraOtra.getIdCarrera().toString()))
                .andExpect(status().isForbidden());

        assertThat(facultadRepository.count()).isEqualTo(2);
        assertThat(carreraRepository.count()).isEqualTo(2);
    }
}
