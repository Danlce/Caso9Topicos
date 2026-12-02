package com.example.proyecto.carga;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.repository.CarreraRepository;

/** TASK-06: plantillas descargables para la carga masiva. */
@Service
public class PlantillaCargaService {

    private final CarreraRepository carreraRepository;

    public PlantillaCargaService(CarreraRepository carreraRepository) {
        this.carreraRepository = carreraRepository;
    }

    public byte[] plantillaCsv() {
        // BOM para que Excel abra el archivo con tildes correctas
        String csv = "﻿" + String.join(",", LectorArchivoGraduados.COLUMNAS) + "\r\n";
        return csv.getBytes(StandardCharsets.UTF_8);
    }

    public byte[] plantillaExcel() {
        try (XSSFWorkbook libro = new XSSFWorkbook();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            CellStyle negrita = libro.createCellStyle();
            Font fuente = libro.createFont();
            fuente.setBold(true);
            negrita.setFont(fuente);

            CreationHelper helper = libro.getCreationHelper();
            CellStyle textoPlano = libro.createCellStyle();
            textoPlano.setDataFormat(helper.createDataFormat().getFormat("@"));
            CellStyle formatoFecha = libro.createCellStyle();
            formatoFecha.setDataFormat(helper.createDataFormat().getFormat("yyyy-mm-dd"));

            // Hoja 1: datos a llenar
            Sheet hoja = libro.createSheet("Graduados");
            Row encabezado = hoja.createRow(0);
            for (int i = 0; i < LectorArchivoGraduados.COLUMNAS.size(); i++) {
                encabezado.createCell(i).setCellValue(LectorArchivoGraduados.COLUMNAS.get(i));
                encabezado.getCell(i).setCellStyle(negrita);
                hoja.setColumnWidth(i, 28 * 256);
                // El documento como texto para que Excel no lo convierta en número o fecha
                hoja.setDefaultColumnStyle(i, i == 4 ? formatoFecha : textoPlano);
            }
            hoja.createFreezePane(0, 1);

            // Hoja 2: valores válidos de universidad y carrera
            Sheet ayuda = libro.createSheet("Valores válidos");
            Row titulo = ayuda.createRow(0);
            String[] columnas = {"id_universidad", "universidad", "estado universidad", "carrera", "estado carrera"};
            for (int i = 0; i < columnas.length; i++) {
                titulo.createCell(i).setCellValue(columnas[i]);
                titulo.getCell(i).setCellStyle(negrita);
                ayuda.setColumnWidth(i, 26 * 256);
            }
            int r = 1;
            for (Carrera c : carreraRepository.findAll()) {
                if (c.getFacultad() == null || c.getFacultad().getUniversidad() == null) {
                    continue;
                }
                Row fila = ayuda.createRow(r++);
                fila.createCell(0).setCellValue(c.getFacultad().getUniversidad().getIdUniversidad());
                fila.createCell(1).setCellValue(c.getFacultad().getUniversidad().getNombre());
                fila.createCell(2).setCellValue(c.getFacultad().getUniversidad().getEstado());
                fila.createCell(3).setCellValue(c.getNombre());
                fila.createCell(4).setCellValue(c.getEstado());
            }
            Row nota = ayuda.createRow(r + 1);
            nota.createCell(0).setCellValue(
                    "En la columna universidad puede escribir el ID o el nombre. Solo se aceptan universidades y carreras activas.");

            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar la plantilla de Excel", e);
        }
    }
}
