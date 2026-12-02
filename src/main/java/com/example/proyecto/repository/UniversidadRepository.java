package com.example.proyecto.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.proyecto.entity.Universidad;

public interface UniversidadRepository
        extends JpaRepository<Universidad, Integer> {

}
