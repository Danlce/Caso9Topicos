package com.example.proyecto.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;

@Service
public class CarreraService {

    private final CarreraRepository carreraRepository;
    private final FacultadRepository facultadRepository;

    public CarreraService(
            CarreraRepository carreraRepository,
            FacultadRepository facultadRepository) {

        this.carreraRepository = carreraRepository;
        this.facultadRepository = facultadRepository;
    }

    // Listar todas las carreras
    public List<Carrera> listarCarreras() {
        return carreraRepository.findAll();
    }

    // Listar carreras de una facultad
    public List<Carrera> listarPorFacultad(Integer idFacultad) {
        return carreraRepository.findByFacultadIdFacultad(idFacultad);
    }

    // Listar carreras de una universidad
    public List<Carrera> listarPorUniversidad(Integer idUniversidad) {
        return carreraRepository
                .findByFacultadUniversidadIdUniversidad(idUniversidad);
    }

    // Guardar una carrera
    public Carrera guardarCarrera(
            String nombre,
            Integer duracionAnos,
            String grado,
            String modalidad,
            String estado,
            Integer idFacultad) {

        Facultad facultad = facultadRepository
                .findById(idFacultad)
                .orElseThrow(() ->
                    new RuntimeException("Facultad no encontrada"));

        Carrera carrera = new Carrera();

        carrera.setNombre(nombre);
        carrera.setDuracionAnos(duracionAnos);
        carrera.setGrado(grado);
        carrera.setModalidad(modalidad);
        carrera.setEstado(estado);
        carrera.setFacultad(facultad);

        return carreraRepository.save(carrera);
    }

    // Editar una carrera
    public void editarCarrera(
            Integer idCarrera,
            String nombre,
            Integer duracionAnos,
            String grado,
            String modalidad,
            String estado,
            Integer idFacultad) {

        Carrera carrera = carreraRepository
                .findById(idCarrera)
                .orElseThrow(() ->
                    new RuntimeException("Carrera no encontrada"));

        Facultad facultad = facultadRepository
                .findById(idFacultad)
                .orElseThrow(() ->
                    new RuntimeException("Facultad no encontrada"));

        carrera.setNombre(nombre);
        carrera.setDuracionAnos(duracionAnos);
        carrera.setGrado(grado);
        carrera.setModalidad(modalidad);
        carrera.setEstado(estado);
        carrera.setFacultad(facultad);

        carreraRepository.save(carrera);
    }

    // Eliminar una carrera
    public void eliminarCarrera(Integer idCarrera) {

        Carrera carrera = carreraRepository
                .findById(idCarrera)
                .orElseThrow(() ->
                    new RuntimeException("Carrera no encontrada"));

        carreraRepository.delete(carrera);
    }
}