package com.example.proyecto.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.proyecto.entity.TituloPdf;

public interface TituloPdfRepository extends JpaRepository<TituloPdf, Integer> {

    Optional<TituloPdf> findByHashSha256(String hashSha256);
}
