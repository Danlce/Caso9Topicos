package com.example.proyecto.carga;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;

import com.example.proyecto.entity.Graduado;

/** QA-S07 – TASK-11 y TASK-12: casos de carga masiva y persistencia de datos. */
class CargaMasivaServiceTest extends CargaMasivaBaseTest {

    @Autowired CargaMasivaService service;
    @Autowired GraduadoLoteService loteService;

    // ---------------------------------------------------------- TASK-11

    @Test
    @DisplayName("CSV válido: todas las filas se guardan")
    void csvValido() {
        ResultadoCarga r = service.procesar(csv("graduados.csv",
                ENCABEZADO,
                "8-1032-41,Cristina Jordán,Universidad Tecnológica,Ingeniería de Software,2025-12-15",
                "8-1015-2352,Joaquín Concepción," + utp.getIdUniversidad() + ",ingenieria de software,15/12/2025"));

        assertThat(r.isExitoso()).isTrue();
        assertThat(r.getTotalFilas()).isEqualTo(2);
        assertThat(r.getInsertadas()).isEqualTo(2);
        assertThat(r.getRechazadas()).isZero();
        assertThat(graduadoRepository.count()).isEqualTo(2);

        Graduado g = graduadoRepository.findAll().stream()
                .filter(x -> x.getDocumento().equals("8-1015-2352")).findFirst().orElseThrow();
        assertThat(g.getCarrera()).isEqualTo("Ingeniería de Software"); // se guarda el nombre oficial
        assertThat(g.getUniversidad().getIdUniversidad()).isEqualTo(utp.getIdUniversidad());
        assertThat(g.getFecha_graduacion()).isEqualTo(LocalDate.of(2025, 12, 15));
    }

    @Test
    @DisplayName("CSV con punto y coma (Excel en español) y BOM")
    void csvPuntoYComaConBom() {
        ResultadoCarga r = service.procesar(csv("graduados.csv",
                "﻿documento;nombre;universidad;carrera;fecha_graduacion",
                "8-111-222;Ana Pérez;Universidad Tecnológica;Ingeniería de Software;2024-06-30"));

        assertThat(r.getInsertadas()).isEqualTo(1);
        assertThat(graduadoRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Excel válido: celdas de texto y de fecha")
    void excelValido() throws Exception {
        ResultadoCarga r = service.procesar(excel("graduados.xlsx",
                new Object[] {"8-1032-41", "Cristina Jordán", "Universidad Tecnológica", "Ingeniería de Software", "2025-12-15"},
                new Object[] {"20-14-7829", "Diego Jaimes", utp.getIdUniversidad(), "Ingeniería de Software", "2024-01-20"}));

        assertThat(r.getErrores()).isEmpty();
        assertThat(r.getInsertadas()).isEqualTo(2);
        assertThat(graduadoRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Filas inválidas se rechazan con su motivo y las válidas se guardan")
    void filasInvalidas() {
        ResultadoCarga r = service.procesar(csv("graduados.csv",
                ENCABEZADO,
                "8-1-1,Válido Uno,Universidad Tecnológica,Ingeniería de Software,2025-01-01",   // fila 2 ok
                ",Sin Documento,Universidad Tecnológica,Ingeniería de Software,2025-01-01",     // fila 3
                "8-1-3,Fecha Mala,Universidad Tecnológica,Ingeniería de Software,31/02/2025",   // fila 4
                "8-1-4,Sin Universidad,Universidad Fantasma,Ingeniería de Software,2025-01-01", // fila 5
                "8-1-5,Carrera Ajena,Universidad Tecnológica,Medicina,2025-01-01",              // fila 6
                "8-1-6,Carrera Inactiva,Universidad Tecnológica,Arquitectura,2025-01-01",       // fila 7
                "8-1-7,Universidad Inactiva,Universidad Cerrada,Derecho,2025-01-01",            // fila 8
                "8-1-8,123,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));        // fila 9

        assertThat(r.getTotalFilas()).isEqualTo(8);
        assertThat(r.getInsertadas()).isEqualTo(1);
        assertThat(r.getRechazadas()).isEqualTo(7);
        assertThat(graduadoRepository.count()).isEqualTo(1);

        assertThat(motivo(r, 3)).contains("documento obligatorio");
        assertThat(motivo(r, 4)).contains("fecha_graduacion inválida");
        assertThat(motivo(r, 5)).contains("no existe");
        assertThat(motivo(r, 6)).contains("no está registrada");
        assertThat(motivo(r, 7)).contains("inactiva");
        assertThat(motivo(r, 8)).contains("inactiva");
        assertThat(motivo(r, 9)).contains("nombre inválido");
    }

    @Test
    @DisplayName("Duplicados dentro del archivo y contra la base de datos")
    void duplicados() {
        service.procesar(csv("primera.csv", ENCABEZADO,
                "8-1032-41,Cristina Jordán,Universidad Tecnológica,Ingeniería de Software,2025-12-15"));

        ResultadoCarga r = service.procesar(csv("segunda.csv", ENCABEZADO,
                "8-1032-41,Cristina Otra,Universidad Tecnológica,Ingeniería de Software,2025-12-15", // ya en BD
                "8-2-2,Nuevo Uno,Universidad Tecnológica,Ingeniería de Software,2025-12-15",
                "8-2-2,Nuevo Repetido,Universidad Tecnológica,Ingeniería de Software,2025-12-15"));  // repetido

        assertThat(r.getInsertadas()).isEqualTo(1);
        assertThat(r.getRechazadas()).isEqualTo(2);
        assertThat(motivo(r, 2)).contains("ya existe");
        assertThat(motivo(r, 4)).contains("duplicado en el archivo").contains("fila 3");
        assertThat(graduadoRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Formatos no permitidos: .txt, .xlsm, .xls y Excel renombrado a .csv")
    void formatoNoPermitido() throws Exception {
        String fila = "8-1-1,Ana Pérez,Universidad Tecnológica,Ingeniería de Software,2025-01-01";

        assertThat(service.procesar(csv("graduados.txt", ENCABEZADO, fila)).getErrorGeneral())
                .contains("Formato no permitido");
        assertThat(service.procesar(csv("macros.xlsm", ENCABEZADO, fila)).getErrorGeneral())
                .contains("macros");
        assertThat(service.procesar(csv("viejo.xls", ENCABEZADO, fila)).getErrorGeneral())
                .contains("no permitido");

        MockMultipartFile xlsx = excel("x.xlsx", new Object[] {"8-1-1", "Ana", "1", "x", "2025-01-01"});
        MockMultipartFile disfrazado = new MockMultipartFile("archivo", "disfrazado.csv", "text/csv", xlsx.getBytes());
        assertThat(service.procesar(disfrazado).getErrorGeneral()).contains("no corresponde a un CSV");

        MockMultipartFile falso = new MockMultipartFile("archivo", "falso.xlsx", "application/octet-stream",
                "esto no es un excel".getBytes());
        assertThat(service.procesar(falso).getErrorGeneral()).contains("no corresponde a un archivo .xlsx");

        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Archivo vacío o solo con encabezado")
    void archivoVacio() {
        MockMultipartFile vacio = new MockMultipartFile("archivo", "vacio.csv", "text/csv", new byte[0]);
        assertThat(service.procesar(vacio).getErrorGeneral()).contains("vacío");
        assertThat(service.procesar(csv("solo.csv", ENCABEZADO)).getErrorGeneral()).contains("no tiene filas");
        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Encabezado distinto a la plantilla se rechaza")
    void encabezadoIncorrecto() {
        ResultadoCarga r = service.procesar(csv("mal.csv", "cedula,nombre,uni,carrera,fecha",
                "8-1-1,Ana,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));
        assertThat(r.getErrorGeneral()).contains("encabezado");
        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Seguridad: inyección de fórmulas (=, +, -, @) en CSV y Excel")
    void inyeccionDeFormulas() throws Exception {
        ResultadoCarga r = service.procesar(csv("formulas.csv", ENCABEZADO,
                "8-1-1,=HYPERLINK(\"http://malo\"),Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "+8-1-2,Ana,Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "8-1-3,@SUM(A1),Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "-8-1-4,Luis,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));
        assertThat(r.getInsertadas()).isZero();
        assertThat(r.getErrores()).allSatisfy(e -> assertThat(e.motivo()).contains("fórmula"));

        // En Excel, una celda con fórmula real tampoco se acepta ni se evalúa
        MockMultipartFile x = excel("f.xlsx", new Object[] {"=1+1", "Ana", "Universidad Tecnológica", "Ingeniería de Software", "2025-01-01"});
        assertThat(service.procesar(x).getInsertadas()).isZero();
        assertThat(graduadoRepository.count()).isZero();
    }

    // ---------------------------------------------------------- TASK-12

    @Test
    @DisplayName("Persistencia: conteo antes y después, sin duplicados")
    void conteoAntesYDespues() {
        long antes = graduadoRepository.count();

        service.procesar(csv("a.csv", ENCABEZADO,
                "8-9-1,Ana Uno,Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "8-9-2,Ana Dos,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));
        assertThat(graduadoRepository.count()).isEqualTo(antes + 2);

        // Subir el mismo archivo otra vez no debe crear duplicados
        ResultadoCarga repetido = service.procesar(csv("a.csv", ENCABEZADO,
                "8-9-1,Ana Uno,Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "8-9-2,Ana Dos,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));
        assertThat(repetido.getInsertadas()).isZero();
        assertThat(repetido.getRechazadas()).isEqualTo(2);
        assertThat(graduadoRepository.count()).isEqualTo(antes + 2);
    }

    @Test
    @DisplayName("Rollback: si una inserción del lote falla no queda nada guardado")
    void rollbackDelLote() {
        long antes = graduadoRepository.count();

        Graduado a = nuevo("8-7-1");
        Graduado b = nuevo("8-7-1"); // mismo documento: la BD lo rechaza por la restricción UNIQUE

        try {
            loteService.insertarLote(List.of(a, b));
        } catch (DataIntegrityViolationException esperado) {
            // la primera fila ya se había insertado dentro de la transacción
        }
        assertThat(graduadoRepository.count()).isEqualTo(antes);
    }

    @Test
    @DisplayName("Rendimiento: 1,000 filas en menos de 10 segundos")
    void milFilasEnMenosDeDiezSegundos() {
        List<String> lineas = new ArrayList<>();
        lineas.add(ENCABEZADO);
        for (int i = 1; i <= 1000; i++) {
            lineas.add("P-" + i + ",Graduado Prueba,Universidad Tecnológica,Ingeniería de Software,2025-01-01");
        }
        long inicio = System.currentTimeMillis();
        ResultadoCarga r = service.procesar(csv("mil.csv", lineas.toArray(String[]::new)));
        long ms = System.currentTimeMillis() - inicio;

        assertThat(r.getInsertadas()).isEqualTo(1000);
        assertThat(graduadoRepository.count()).isEqualTo(1000);
        assertThat(ms).isLessThan(10_000);
    }

    // ------------------------------------------------------------------

    private static String motivo(ResultadoCarga r, int fila) {
        return r.getErrores().stream().filter(e -> e.fila() == fila)
                .map(ResultadoCarga.ErrorFila::motivo).findFirst()
                .orElseThrow(() -> new AssertionError("La fila " + fila + " no fue rechazada: " + r.getErrores()));
    }

    private Graduado nuevo(String documento) {
        Graduado g = new Graduado();
        g.setDocumento(documento);
        g.setNombre("Prueba Rollback");
        g.setCarrera("Ingeniería de Software");
        g.setFecha_graduacion(LocalDate.of(2025, 1, 1));
        g.setUniversidad(utp);
        return g;
    }
}
