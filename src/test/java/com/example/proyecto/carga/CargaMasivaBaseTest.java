package com.example.proyecto.carga;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;

/**
 * Base de las pruebas de carga masiva (QA-S07).
 * Usa H2 en memoria para que las pruebas corran igual en local y en GitLab CI
 * sin depender de MySQL. Antes de cada prueba deja datos conocidos:
 *  - "Universidad Tecnológica" (activa) con la carrera "Ingeniería de Software" (activa)
 *    y "Arquitectura" (inactiva)
 *  - "Universidad Cerrada" (inactiva) con la carrera "Derecho"
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:carga;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
abstract class CargaMasivaBaseTest {

    static final String ENCABEZADO = "documento,nombre,universidad,carrera,fecha_graduacion";

    @Autowired protected GraduadoRepository graduadoRepository;
    @Autowired protected UniversidadRepository universidadRepository;
    @Autowired protected FacultadRepository facultadRepository;
    @Autowired protected CarreraRepository carreraRepository;
    @Autowired protected UsuarioRepository usuarioRepository;

    protected Universidad utp;
    protected Universidad cerrada;
    private Usuario rector;

    @BeforeEach
    void prepararDatos() {
        carreraRepository.deleteAll();
        facultadRepository.deleteAll();
        usuarioRepository.deleteAll();
        graduadoRepository.deleteAll();
        universidadRepository.deleteAll();

        utp = universidad("Universidad Tecnológica", "Activa");
        cerrada = universidad("Universidad Cerrada", "Inactiva");

        // Cada facultad exige un rector asignado
        rector = new Usuario();
        rector.setNombre("Rector de Prueba");
        rector.setCorreo("rector@prueba.test");
        rector.setPassword("prueba");
        rector.setRol("Rector");
        rector.setUniversidad(utp);
        rector = usuarioRepository.save(rector);

        Facultad sistemas = facultad("Facultad de Sistemas", utp);
        carrera("Ingeniería de Software", "Activa", sistemas);
        carrera("Arquitectura", "Inactiva", sistemas);
        carrera("Derecho", "Activa", facultad("Facultad de Derecho", cerrada));
    }

    // ------------------------------------------------------------ archivos

    protected static MockMultipartFile csv(String nombre, String... lineas) {
        String contenido = String.join("\n", lineas) + "\n";
        return new MockMultipartFile("archivo", nombre, "text/csv", contenido.getBytes(StandardCharsets.UTF_8));
    }

    protected static MockMultipartFile excel(String nombre, Object[]... filas) throws IOException {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Graduados");
            String[] encabezado = ENCABEZADO.split(",");
            Row r0 = hoja.createRow(0);
            for (int i = 0; i < encabezado.length; i++) {
                r0.createCell(i).setCellValue(encabezado[i]);
            }
            for (int f = 0; f < filas.length; f++) {
                Row r = hoja.createRow(f + 1);
                for (int c = 0; c < filas[f].length; c++) {
                    Object v = filas[f][c];
                    if (v instanceof Number n) {
                        r.createCell(c).setCellValue(n.doubleValue());
                    } else {
                        r.createCell(c).setCellValue(String.valueOf(v));
                    }
                }
            }
            libro.write(out);
            return new MockMultipartFile("archivo", nombre,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        }
    }

    // ------------------------------------------------------------ datos

    private Universidad universidad(String nombre, String estado) {
        Universidad u = new Universidad();
        u.setNombre(nombre);
        u.setTipo("Pública");
        u.setEstado(estado);
        return universidadRepository.save(u);
    }

    private Facultad facultad(String nombre, Universidad u) {
        Facultad f = new Facultad();
        f.setNombre(nombre);
        f.setUniversidad(u);
        f.setRector(rector);
        return facultadRepository.save(f);
    }

    private void carrera(String nombre, String estado, Facultad f) {
        Carrera c = new Carrera();
        c.setNombre(nombre);
        c.setEstado(estado);
        c.setModalidad("Presencial");
        c.setFacultad(f);
        carreraRepository.save(c);
    }
}
