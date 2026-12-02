package com.example.proyecto.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.proyecto.entity.Carrera;

public interface CarreraRepository
        extends JpaRepository<Carrera, Integer> {

    // Carreras de una facultad
    List<Carrera> findByFacultadIdFacultad(Integer idFacultad);

    // Carreras de una universidad a través de la facultad
    List<Carrera> findByFacultadUniversidadIdUniversidad(Integer idUniversidad);
}