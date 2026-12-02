package com.example.proyecto.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.example.proyecto.entity.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
	// Sprint 8: la contraseña ya no se busca en la consulta; se verifica con BCrypt
	Optional<Usuario> findByCorreoAndEstado(String correo, String estado);
	
	List<Usuario> findByRol(String rol);

	// Portal del graduado: un graduado tiene como máximo una cuenta
	Optional<Usuario> findByGraduado_IdGraduado(Integer idGraduado);

	// Cuentas automáticas de graduados: correos ya ocupados (en minúsculas)
	@Query("select lower(u.correo) from Usuario u where u.correo is not null")
	List<String> findTodosLosCorreos();

	// Gestión de graduados: correo de la cuenta de cada graduado -> [idGraduado, correo]
	@Query("select u.graduado.idGraduado, u.correo from Usuario u where u.graduado is not null")
	List<Object[]> findCorreosDeGraduados();
}
