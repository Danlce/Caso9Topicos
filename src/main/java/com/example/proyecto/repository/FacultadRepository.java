package com.example.proyecto.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.proyecto.entity.Facultad;

public interface FacultadRepository extends JpaRepository<Facultad, Integer> {

    List<Facultad> findByUniversidadIdUniversidad(Integer idUniversidad);
}