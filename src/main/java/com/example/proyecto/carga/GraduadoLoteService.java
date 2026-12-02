package com.example.proyecto.carga;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.service.CuentaGraduadoService;

/**
 * TASK-04: inserción por lotes dentro de una sola transacción.
 * Si falla cualquier inserción, se hace rollback y no queda ningún graduado
 * del lote a medio guardar. Está en un bean aparte para que @Transactional
 * funcione al llamarlo desde CargaMasivaService.
 * Cada graduado recibe su cuenta (correo nombre.apellido@gmail.com y contraseña inicial)
 * dentro de la misma transacción: no queda un graduado sin cuenta ni una cuenta sin graduado.
 */
@Service
public class GraduadoLoteService {

    private final GraduadoRepository graduadoRepository;
    private final CuentaGraduadoService cuentaGraduadoService;

    public GraduadoLoteService(GraduadoRepository graduadoRepository, CuentaGraduadoService cuentaGraduadoService) {
        this.graduadoRepository = graduadoRepository;
        this.cuentaGraduadoService = cuentaGraduadoService;
    }

    @Transactional
    public int insertarLote(List<Graduado> graduados) {
        List<Graduado> guardados = graduadoRepository.saveAll(graduados);
        graduadoRepository.flush();

        // Los correos ocupados se leen una vez y se van completando para repartir miguel.sabes, miguel.sabes1...
        Set<String> correos = cuentaGraduadoService.correosEnUso();
        for (Graduado g : guardados) {
            cuentaGraduadoService.crearCuenta(g, correos);
        }
        return graduados.size();
    }
}
