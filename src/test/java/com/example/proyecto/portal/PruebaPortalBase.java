package com.example.proyecto.portal;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.example.proyecto.auditoria.AuditoriaRepository;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.TituloPdfRepository;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.CabecerasSeguridadFilter;
import com.example.proyecto.seguridad.LimiteSolicitudesFilter;
import com.example.proyecto.service.UsuarioService;

/**
 * Base de las pruebas del Sprint 8 (portal público y seguridad).
 * H2 en memoria con datos conocidos:
 *  - Títulos Firmado (con firma), Pendiente y Anulado del graduado "Cristina Jordán".
 *  - Usuarios Administrador General, Administrador Local, Secretario y Rector (UTP) con contraseña
 *    "Clave-Prueba-1" (cifrada con BCrypt).
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:portal;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "app.portal.url-publica=https://titulos.ejemplo.test",
        "app.seguridad.limite-login-por-minuto=1000",
        "app.seguridad.limite-portal-por-minuto=1000"
})
public abstract class PruebaPortalBase {

    public static final String CLAVE = "Clave-Prueba-1";
    public static final String DOCUMENTO = "8-1032-41";

    @Autowired protected WebApplicationContext contexto;
    @Autowired protected LimiteSolicitudesFilter limiteFilter;
    @Autowired protected CabecerasSeguridadFilter cabecerasFilter;

    @Autowired protected TituloPdfRepository tituloPdfRepository;
    @Autowired protected TituloRepository tituloRepository;
    @Autowired protected GraduadoRepository graduadoRepository;
    @Autowired protected CarreraRepository carreraRepository;
    @Autowired protected FacultadRepository facultadRepository;
    @Autowired protected UsuarioRepository usuarioRepository;
    @Autowired protected UniversidadRepository universidadRepository;
    @Autowired protected UsuarioService usuarioService;
    @Autowired protected AuditoriaRepository auditoriaRepository;

    protected MockMvc mvc;
    protected Universidad utp;
    protected Graduado cristina;
    /** admin = Administrador Local de la UTP; adminGeneral administra la plataforma. */
    protected Usuario adminGeneral, admin, secretario, rector;
    protected Titulo firmado, pendiente, anulado;

    @BeforeEach
    void prepararPortal() throws IOException {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).addFilters(cabecerasFilter, limiteFilter).build();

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

        adminGeneral = usuario("Administrador General Prueba", "general@prueba.test", "Administrador General");
        admin = usuario("Administrador Prueba", "admin@prueba.test", "Administrador Local");
        secretario = usuario("Secretaria Prueba", "secretario@prueba.test", "Secretario");
        rector = usuario("Rectora Prueba", "rector@prueba.test", "Rector");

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

        cristina = new Graduado();
        cristina.setNombre("Cristina Jordán");
        cristina.setDocumento(DOCUMENTO);
        cristina.setCarrera("Ingeniería de Software");
        cristina.setFecha_graduacion(java.time.LocalDate.of(2025, 12, 15));
        cristina.setUniversidad(utp);
        cristina = graduadoRepository.save(cristina);

        firmado = titulo("Firmado", "A1B2C3D4E5F60718293A4B5C6D7E8F90", firmaPng());
        firmado.setRector(rector);
        firmado = tituloRepository.save(firmado);
        pendiente = titulo("Pendiente", "0F1E2D3C4B5A69788796A5B4C3D2E1F0", null);
        anulado = titulo("Anulado", "FFEEDDCCBBAA99887766554433221100", null);
    }

    protected MockHttpSession sesion(Usuario u) {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute("usuarioId", u.getidUsuario());
        s.setAttribute("tipoUsuario", u.getRol());
        return s;
    }

    private Usuario usuario(String nombre, String correo, String rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setCorreo(correo);
        u.setPassword(CLAVE);
        u.setRol(rol);
        u.setEstado("Activo");
        if (com.example.proyecto.seguridad.Roles.local(rol)) {
            u.setUniversidad(utp);
        }
        return usuarioService.guardar(u);
    }

    private Titulo titulo(String estado, String codigo, byte[] firma) {
        Titulo t = new Titulo();
        t.setGraduado(cristina);
        t.setUniversidad(utp);
        t.setCarrera("Ingeniería de Software");
        t.setFecha_emision("2025-12-20");
        t.setEstado(estado);
        t.setCodigo_verificacion(codigo);
        t.setFirma(firma);
        return tituloRepository.save(t);
    }

    protected static byte[] firmaPng() throws IOException {
        BufferedImage img = new BufferedImage(300, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0, 0, 120));
        g.setStroke(new java.awt.BasicStroke(3));
        g.drawLine(20, 70, 90, 30);
        g.drawLine(90, 30, 150, 75);
        g.drawLine(150, 75, 270, 25);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "PNG", out);
        return out.toByteArray();
    }
}
