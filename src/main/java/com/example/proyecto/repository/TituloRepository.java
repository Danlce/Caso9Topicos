package com.example.proyecto.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.proyecto.entity.Titulo;

public interface TituloRepository
        extends JpaRepository<Titulo, Integer> {

    // Portal público: búsqueda por código de verificación
    @Query("select t from Titulo t where t.codigo_verificacion = :codigo")
    Optional<Titulo> findByCodigoVerificacion(String codigo);

    // Portal del graduado: solo los títulos de ese graduado
    @Query("select t from Titulo t where t.graduado.idGraduado = :idGraduado order by t.fecha_emision desc, t.idTitulo desc")
    List<Titulo> findByGraduado(Integer idGraduado);

    // Portal del graduado: el título solo se encuentra si es del graduado (evita ver títulos ajenos)
    @Query("select t from Titulo t where t.idTitulo = :idTitulo and t.graduado.idGraduado = :idGraduado")
    Optional<Titulo> findDelGraduado(Integer idTitulo, Integer idGraduado);
}
