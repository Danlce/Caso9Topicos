
package com.example.proyecto.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.repository.TituloRepository;

@Service
public class TituloService {

    private final TituloRepository tituloRepository;

    public TituloService(TituloRepository tituloRepository) {
        this.tituloRepository = tituloRepository;
    }

    // LISTAR TODOS LOS TÍTULOS
    @Transactional(readOnly = true)
    public List<Titulo> listarTitulos() {
        return tituloRepository.findAll();
    }

    // BUSCAR UN TÍTULO POR ID
    @Transactional(readOnly = true)
    public Titulo buscarPorId(Integer id) {
        return tituloRepository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException(
                        "No se encontró el título con ID: " + id
                    )
                );
    }

    // REGISTRAR UN NUEVO TÍTULO
    @Transactional
    public Titulo guardarTitulo(Titulo titulo) {
        return tituloRepository.save(titulo);
    }

    // ACTUALIZAR UN TÍTULO EXISTENTE
    @Transactional
    public Titulo actualizarTitulo(Titulo titulo) {

        if (titulo.getIdTitulo() == null ||
                !tituloRepository.existsById(titulo.getIdTitulo())) {

            throw new RuntimeException(
                "El título que intentas actualizar no existe."
            );
        }

        return tituloRepository.save(titulo);
    }

    // ELIMINAR UN TÍTULO
    @Transactional
    public void eliminarTitulo(Integer id) {

        if (!tituloRepository.existsById(id)) {
            throw new RuntimeException(
                "El título que intentas eliminar no existe."
            );
        }

        tituloRepository.deleteById(id);
    }
    
    public String generarCodigoVerificacion() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase();
    }

    /**
     * Graduados que todavía no tienen un título vigente de su carrera
     * (un título Anulado no cuenta: se puede volver a emitir).
     */
    @Transactional(readOnly = true)
    public List<Graduado> sinTitulo(List<Graduado> graduados) {
        List<Titulo> titulos = tituloRepository.findAll();
        return graduados.stream()
                .filter(g -> g.getUniversidad() != null && g.getCarrera() != null && !g.getCarrera().isBlank())
                .filter(g -> titulos.stream().noneMatch(t -> mismoTitulo(t, g)))
                .toList();
    }

    private static boolean mismoTitulo(Titulo t, Graduado g) {
        return t.getGraduado() != null
                && g.getIdGraduado().equals(t.getGraduado().getIdGraduado())
                && !"Anulado".equalsIgnoreCase(t.getEstado())
                && t.getCarrera() != null
                && t.getCarrera().trim().equalsIgnoreCase(g.getCarrera().trim());
    }

    /**
     * Titulación sin proceso individual: crea un título Pendiente (para la firma del
     * Rector) a cada graduado de la lista que aún no tenga uno vigente de su carrera.
     * Se vuelve a comprobar aquí, dentro de la transacción, para no duplicar títulos.
     */
    @Transactional
    public List<Titulo> titularGraduados(List<Graduado> graduados, String fechaEmision) {
        List<Titulo> creados = new java.util.ArrayList<>();
        for (Graduado g : sinTitulo(graduados)) {
            Titulo t = new Titulo();
            t.setGraduado(g);
            t.setUniversidad(g.getUniversidad());
            t.setCarrera(g.getCarrera().trim());
            t.setFecha_emision(fechaEmision);
            t.setEstado("Pendiente");
            t.setCodigo_verificacion(generarCodigoVerificacion());
            creados.add(tituloRepository.save(t));
        }
        return creados;
    }
}
