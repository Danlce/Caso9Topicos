package com.example.proyecto.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.proyecto.entity.Graduado;

public interface GraduadoRepository
        extends JpaRepository<Graduado, Integer> {

    // Carga masiva: documentos del archivo que ya existen en la base de datos
    @Query("select g.documento from Graduado g where g.documento in :documentos")
    List<String> findDocumentosExistentes(Collection<String> documentos);

    // Portal del graduado: la cuenta se vincula por el documento de identidad
    Optional<Graduado> findByDocumento(String documento);
}
