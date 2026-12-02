package com.example.proyecto.auditoria;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.proyecto.auditoria.Auditoria.Accion;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {

    /** Filtros opcionales de la pantalla de auditoría (null = sin filtro). */
    @Query("""
            select a from Auditoria a
            where (:accion is null or a.accion = :accion)
              and (:entidad is null or a.entidad = :entidad)
              and (:usuario is null or lower(a.usuarioCorreo) like :usuario or lower(a.usuarioNombre) like :usuario)
              and (:desde is null or a.fecha >= :desde)
              and (:hasta is null or a.fecha < :hasta)
              and (:idElemento is null or a.idElemento = :idElemento)
              and (:idUniversidad is null or a.idUniversidad = :idUniversidad)
            order by a.fecha desc, a.idAuditoria desc
            """)
    List<Auditoria> buscar(Accion accion, String entidad, String usuario, LocalDateTime desde, LocalDateTime hasta,
                           Integer idElemento, Integer idUniversidad, Pageable pagina);

    List<Auditoria> findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(String entidad, Integer idElemento);
}
