package com.example.proyecto.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/**
 * Sprint 8 – PDF oficial emitido para un título y su huella SHA-256.
 * Se guarda en una tabla aparte para no cargar el archivo cada vez que se
 * listan los títulos. El portal público compara la huella del PDF que sube
 * el verificador con esta.
 */
@Entity
@Table(name = "titulo_pdf")
public class TituloPdf {

    @Id
    @Column(name = "id_titulo")
    private Integer idTitulo;

    @Column(name = "hash_sha256", nullable = false, unique = true, length = 64)
    private String hashSha256;

    @Lob
    @Column(name = "archivo", nullable = false)
    private byte[] archivo;

    @Column(name = "generado_en", nullable = false)
    private LocalDateTime generadoEn;

    public Integer getIdTitulo() { return idTitulo; }
    public void setIdTitulo(Integer idTitulo) { this.idTitulo = idTitulo; }

    public String getHashSha256() { return hashSha256; }
    public void setHashSha256(String hashSha256) { this.hashSha256 = hashSha256; }

    public byte[] getArchivo() { return archivo; }
    public void setArchivo(byte[] archivo) { this.archivo = archivo; }

    public LocalDateTime getGeneradoEn() { return generadoEn; }
    public void setGeneradoEn(LocalDateTime generadoEn) { this.generadoEn = generadoEn; }
}
