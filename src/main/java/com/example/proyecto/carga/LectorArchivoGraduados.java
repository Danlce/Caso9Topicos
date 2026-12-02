package com.example.proyecto.carga;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * TASK-02: lee el archivo .csv (Commons CSV) o .xlsx (Apache POI) y lo
 * convierte en filas de texto, comprobando el encabezado de la plantilla.
 */
@Component
public class LectorArchivoGraduados {

    /** Columnas de la plantilla, en orden. Coinciden con la tabla graduado. */
    public static final List<String> COLUMNAS =
            List.of("documento", "nombre", "universidad", "carrera", "fecha_graduacion");

    public static final int MAX_FILAS = 5000;

    /** Una fila de datos del archivo. numero = número de fila tal como lo ve el usuario. */
    public record FilaArchivo(int numero, String documento, String nombre,
                              String universidad, String carrera, String fecha) {}

    // ---------------------------------------------------------------- CSV

    public List<FilaArchivo> leerCsv(byte[] contenido) {
        String texto = new String(contenido, StandardCharsets.UTF_8);
        if (texto.startsWith("﻿")) {
            texto = texto.substring(1); // BOM que agrega Excel al guardar como CSV UTF-8
        }
        if (texto.indexOf('\0') >= 0) {
            throw new ArchivoInvalidoException("El archivo no es un CSV de texto válido.");
        }

        // Excel en español guarda los CSV con punto y coma
        String primeraLinea = texto.lines().findFirst().orElse("");
        char separador = contar(primeraLinea, ';') > contar(primeraLinea, ',') ? ';' : ',';

        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setDelimiter(separador)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();

        List<FilaArchivo> filas = new ArrayList<>();
        try (Reader reader = new java.io.StringReader(texto);
             CSVParser parser = CSVParser.parse(reader, formato)) {

            boolean encabezado = true;
            for (CSVRecord registro : parser) {
                List<String> valores = new ArrayList<>();
                registro.forEach(valores::add);

                if (encabezado) {
                    validarEncabezado(valores);
                    encabezado = false;
                    continue;
                }
                if (valores.stream().allMatch(String::isBlank)) {
                    continue;
                }
                agregarFila(filas, (int) parser.getCurrentLineNumber(), valores);
            }
            if (encabezado) {
                throw new ArchivoInvalidoException("El archivo está vacío.");
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            throw new ArchivoInvalidoException("No se pudo leer el CSV: revise comillas y separadores.");
        }
        return filas;
    }

    // ---------------------------------------------------------------- Excel

    public List<FilaArchivo> leerExcel(byte[] contenido) {
        DataFormatter formateador = new DataFormatter(Locale.ROOT);
        List<FilaArchivo> filas = new ArrayList<>();

        try (Workbook libro = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
            if (libro.getNumberOfSheets() == 0) {
                throw new ArchivoInvalidoException("El archivo está vacío.");
            }
            Sheet hoja = libro.getSheetAt(0);
            Row filaEncabezado = hoja.getRow(hoja.getFirstRowNum());
            if (filaEncabezado == null || hoja.getPhysicalNumberOfRows() == 0) {
                throw new ArchivoInvalidoException("El archivo está vacío.");
            }
            validarEncabezado(valoresDeFila(filaEncabezado, formateador));

            for (int i = filaEncabezado.getRowNum() + 1; i <= hoja.getLastRowNum(); i++) {
                Row fila = hoja.getRow(i);
                if (fila == null) {
                    continue;
                }
                List<String> valores = valoresDeFila(fila, formateador);
                if (valores.stream().allMatch(String::isBlank)) {
                    continue;
                }
                agregarFila(filas, i + 1, valores);
            }
        } catch (ArchivoInvalidoException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // Incluye archivos dañados, .xls antiguos renombrados y bombas zip
            throw new ArchivoInvalidoException("No se pudo leer el Excel: el archivo no es un .xlsx válido.");
        }
        return filas;
    }

    private List<String> valoresDeFila(Row fila, DataFormatter formateador) {
        List<String> valores = new ArrayList<>();
        for (int c = 0; c < COLUMNAS.size(); c++) {
            Cell celda = fila.getCell(c);
            if (celda == null) {
                valores.add("");
            } else if (celda.getCellType() == CellType.FORMULA) {
                // Nunca se evalúan fórmulas del archivo subido
                valores.add("=" + celda.getCellFormula());
            } else if (celda.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(celda)) {
                LocalDate fecha = celda.getLocalDateTimeCellValue().toLocalDate();
                valores.add(fecha.toString());
            } else {
                valores.add(formateador.formatCellValue(celda).trim());
            }
        }
        return valores;
    }

    // ---------------------------------------------------------------- comunes

    private void agregarFila(List<FilaArchivo> filas, int numero, List<String> v) {
        if (filas.size() >= MAX_FILAS) {
            throw new ArchivoInvalidoException(
                    "El archivo supera el máximo de " + MAX_FILAS + " filas por carga.");
        }
        filas.add(new FilaArchivo(numero, valor(v, 0), valor(v, 1), valor(v, 2), valor(v, 3), valor(v, 4)));
    }

    private void validarEncabezado(List<String> encabezado) {
        List<String> normalizado = encabezado.stream()
                .map(LectorArchivoGraduados::normalizar)
                .map(s -> s.replace(' ', '_'))
                .filter(s -> !s.isEmpty())
                .toList();
        if (!normalizado.equals(COLUMNAS)) {
            throw new ArchivoInvalidoException(
                    "El encabezado no coincide con la plantilla. Se esperaba: "
                            + String.join(", ", COLUMNAS) + ". Descargue la plantilla.");
        }
    }

    private static String valor(List<String> valores, int i) {
        return i < valores.size() && valores.get(i) != null ? valores.get(i).trim() : "";
    }

    private static int contar(String s, char c) {
        return (int) s.chars().filter(x -> x == c).count();
    }

    /** minúsculas, sin tildes y con espacios simples: para comparar nombres. */
    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
